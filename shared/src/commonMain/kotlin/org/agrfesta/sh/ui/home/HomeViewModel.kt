package org.agrfesta.sh.ui.home

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.agrfesta.sh.ui.api.FieldResult
import org.agrfesta.sh.ui.api.HeatingApiClient
import org.agrfesta.sh.ui.api.HeatingStrategy
import org.agrfesta.sh.ui.api.HomeResponse
import org.agrfesta.sh.ui.api.HomeStreamApiClient
import org.agrfesta.sh.ui.api.HomeStreamEvent
import org.agrfesta.sh.ui.api.SetHeatingEnabledResult
import org.agrfesta.sh.ui.api.SetHeatingStrategyResult
import org.agrfesta.sh.ui.platform.TokenRepository
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class HomeViewModel(
    private val homeStreamApiClient: HomeStreamApiClient,
    private val heatingApiClient: HeatingApiClient,
    private val tokenRepository: TokenRepository,
    private val scope: CoroutineScope,
) {
    private val _uiState = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _homeUpdates = MutableSharedFlow<HomeResponse>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    /** Every event of the stream from now on: [uiState] says nothing when an event repeats the values it has. */
    val homeUpdates: Flow<HomeResponse> = _homeUpdates.asSharedFlow()

    // Android can recreate the activity while the token is being rejected: the event waits for the next collector.
    private val _unauthorizedEvent = Channel<Unit>(Channel.CONFLATED)
    val unauthorizedEvent: Flow<Unit> = _unauthorizedEvent.receiveAsFlow()

    private var streamJob: Job? = null
    private var heatingCommandJob: Job? = null
    private var strategyCommandJob: Job? = null

    fun connectStream() {
        if (streamJob?.isActive == true) return
        streamJob = scope.launch {
            val token = tokenRepository.getToken() ?: run {
                emitUnauthorized()
                return@launch
            }
            var active = true
            while (active) {
                try {
                    homeStreamApiClient.streamHome(token).collect { event ->
                        when (event) {
                            is HomeStreamEvent.Data -> {
                                _uiState.update { it.withHome(event.homeResponse) }
                                _homeUpdates.tryEmit(event.homeResponse)
                            }
                            is HomeStreamEvent.Unauthorized -> {
                                heatingCommandJob?.cancel()
                                strategyCommandJob?.cancel()
                                emitUnauthorized()
                                active = false
                            }
                        }
                    }
                    if (active) transitionToReconnecting()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (_uiState.value is HomeUiState.Success) {
                        transitionToReconnecting()
                    } else {
                        _uiState.value = HomeUiState.Error(e.message ?: "Unknown error")
                        active = false
                    }
                }
            }
        }
    }

    fun setHeatingEnabled(enabled: Boolean) {
        if (heatingCommandJob?.isActive == true) return
        heatingCommandJob = scope.launch {
            val token = tokenRepository.getToken()
                ?: return@launch rejectToken()
            updateSuccess { it.copy(pendingHeatingEnabled = enabled, switchOnFailed = false) }
            when (val result = resultOrNull(HEATING_TIMEOUT) { heatingApiClient.setEnabled(token, enabled) }) {
                is SetHeatingEnabledResult.Success -> updateSuccess {
                    it.withHeatingActive(result.enabled).copy(
                        pendingHeatingEnabled = null,
                        switchOffWarning = if (result.failedHeaters.isEmpty()) null
                        else SwitchOffWarning.HeatersNotConfirmed(result.failedHeaters.size)
                    )
                }
                SetHeatingEnabledResult.Unauthorized -> rejectToken()
                null -> updateSuccess {
                    it.copy(
                        pendingHeatingEnabled = null,
                        switchOnFailed = enabled && !it.data.isHeatingOn(),
                        switchOffWarning = if (enabled) it.switchOffWarning else SwitchOffWarning.CommandNotConfirmed
                    )
                }
            }
        }
    }

    fun setHeatingStrategy(strategy: HeatingStrategy) {
        if (strategyCommandJob?.isActive == true) return
        strategyCommandJob = scope.launch {
            val token = tokenRepository.getToken()
                ?: return@launch rejectToken()
            updateSuccess { it.copy(pendingStrategy = strategy, failedStrategy = null) }
            when (val result = resultOrNull(STRATEGY_TIMEOUT) { heatingApiClient.setStrategy(token, strategy) }) {
                is SetHeatingStrategyResult.Success -> updateSuccess {
                    it.withStrategy(result.strategy).copy(pendingStrategy = null)
                }
                SetHeatingStrategyResult.Unauthorized -> rejectToken()
                null -> updateSuccess {
                    it.copy(
                        pendingStrategy = null,
                        failedStrategy = strategy.takeUnless { requested -> it.data.makesFailureObsolete(requested) }
                    )
                }
            }
        }
    }

    /** To call when a request, of this screen or of another one, is answered with `401`. */
    fun rejectToken() {
        // A stream or a command still open with the rejected token would redirect a second time,
        // even after a new login.
        heatingCommandJob?.cancel()
        strategyCommandJob?.cancel()
        streamJob?.cancel()
        emitUnauthorized()
    }

    fun dismissSwitchOnFailure() {
        updateSuccess { it.copy(switchOnFailed = false) }
    }

    fun dismissSwitchOffWarning() {
        updateSuccess { it.copy(switchOffWarning = null) }
    }

    fun dismissStrategyFailure() {
        updateSuccess { it.copy(failedStrategy = null) }
    }

    /** Returns null when the backend did not confirm the command within the [timeout]. */
    private suspend fun <T : Any> resultOrNull(timeout: Duration, command: suspend () -> T): T? =
        try {
            withTimeoutOrNull(timeout) { command() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

    private fun updateSuccess(transform: (HomeUiState.Success) -> HomeUiState.Success) {
        _uiState.update { if (it is HomeUiState.Success) transform(it) else it }
    }

    companion object {
        private const val RETRY_DELAY_MS = 5_000L

        // A switch-off waits for the heating evaluation in progress, which can take minutes.
        private val HEATING_TIMEOUT = 3.minutes

        // The backend saves the strategy at once, without waiting for an evaluation.
        private val STRATEGY_TIMEOUT = 15.seconds
    }

    private suspend fun transitionToReconnecting() {
        val current = _uiState.value
        if (current is HomeUiState.Success) {
            _uiState.value = current.copy(connectionState = ConnectionState.Reconnecting)
        }
        delay(RETRY_DELAY_MS)
    }

    private fun emitUnauthorized() {
        _uiState.value = HomeUiState.Unauthorized
        _unauthorizedEvent.trySend(Unit)
    }
}

// The outcome of a command survives a new event, except when the event makes it obsolete: heating on contradicts a
// failed switch-on, heating going from off to on ends the warning about the heaters, and a failed strategy change no
// longer matters when the requested strategy is in place or heating is off.
private fun HomeUiState.withHome(home: HomeResponse): HomeUiState.Success =
    if (this is HomeUiState.Success) copy(
        data = home,
        connectionState = ConnectionState.Connected,
        switchOnFailed = switchOnFailed && !home.isHeatingOn(),
        switchOffWarning = if (data.isHeatingOff() && home.isHeatingOn()) null else switchOffWarning,
        failedStrategy = failedStrategy?.takeUnless { home.makesFailureObsolete(it) }
    )
    else HomeUiState.Success(data = home)

private fun HomeUiState.Success.withHeatingActive(active: Boolean) =
    copy(
        data = data.copy(globalState = data.globalState.copy(heatingActive = FieldResult.Success(active))),
        failedStrategy = failedStrategy.takeIf { active }
    )

private fun HomeUiState.Success.withStrategy(strategy: HeatingStrategy) =
    copy(data = data.copy(globalState = data.globalState.copy(strategy = FieldResult.Success(strategy.name))))

private fun HomeResponse.isHeatingOn() = globalState.heatingActive == FieldResult.Success(true)

private fun HomeResponse.isHeatingOff() = globalState.heatingActive == FieldResult.Success(false)

private fun HomeResponse.hasStrategy(strategy: HeatingStrategy) =
    globalState.strategy == FieldResult.Success(strategy.name)

private fun HomeResponse.makesFailureObsolete(requested: HeatingStrategy) = hasStrategy(requested) || isHeatingOff()
