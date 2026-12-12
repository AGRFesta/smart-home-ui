package org.agrfesta.sh.ui.home

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.agrfesta.sh.ui.api.FieldResult
import org.agrfesta.sh.ui.api.HeatingApiClient
import org.agrfesta.sh.ui.api.HomeResponse
import org.agrfesta.sh.ui.api.HomeStreamApiClient
import org.agrfesta.sh.ui.api.HomeStreamEvent
import org.agrfesta.sh.ui.api.SetHeatingEnabledResult
import org.agrfesta.sh.ui.platform.TokenRepository
import kotlin.time.Duration.Companion.minutes

class HomeViewModel(
    private val homeStreamApiClient: HomeStreamApiClient,
    private val heatingApiClient: HeatingApiClient,
    private val tokenRepository: TokenRepository,
    private val scope: CoroutineScope,
) {
    private val _uiState = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _unauthorizedEvent = MutableSharedFlow<Unit>()
    val unauthorizedEvent: SharedFlow<Unit> = _unauthorizedEvent.asSharedFlow()

    private var streamJob: Job? = null
    private var heatingCommandJob: Job? = null

    fun connectStream() {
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
                            is HomeStreamEvent.Data -> _uiState.update { it.withHome(event.homeResponse) }
                            is HomeStreamEvent.Unauthorized -> {
                                heatingCommandJob?.cancel()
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
            val token = tokenRepository.getToken() ?: return@launch redirectFromCommand()
            updateSuccess { it.copy(pendingHeatingEnabled = enabled, switchOnFailed = false) }
            when (val result = sendHeatingEnabled(token, enabled)) {
                is SetHeatingEnabledResult.Success -> updateSuccess {
                    it.withHeatingActive(result.enabled).copy(
                        pendingHeatingEnabled = null,
                        switchOffWarning = if (result.failedHeaters.isEmpty()) null
                        else SwitchOffWarning.HeatersNotConfirmed(result.failedHeaters.size)
                    )
                }
                SetHeatingEnabledResult.Unauthorized -> redirectFromCommand()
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

    fun dismissSwitchOnFailure() {
        updateSuccess { it.copy(switchOnFailed = false) }
    }

    fun dismissSwitchOffWarning() {
        updateSuccess { it.copy(switchOffWarning = null) }
    }

    // A stream still open with the rejected token would redirect a second time, even after a new login.
    private suspend fun redirectFromCommand() {
        streamJob?.cancel()
        emitUnauthorized()
    }

    /** Returns null when the backend did not confirm the command. */
    private suspend fun sendHeatingEnabled(token: String, enabled: Boolean): SetHeatingEnabledResult? =
        try {
            withTimeoutOrNull(COMMAND_TIMEOUT) { heatingApiClient.setEnabled(token, enabled) }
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
        private val COMMAND_TIMEOUT = 3.minutes
    }

    private suspend fun transitionToReconnecting() {
        val current = _uiState.value
        if (current is HomeUiState.Success) {
            _uiState.value = current.copy(connectionState = ConnectionState.Reconnecting)
        }
        delay(RETRY_DELAY_MS)
    }

    private suspend fun emitUnauthorized() {
        _uiState.value = HomeUiState.Unauthorized
        _unauthorizedEvent.emit(Unit)
    }
}

// The outcome of the heating command survives a new event, except when the event makes it obsolete: heating on
// contradicts a failed switch-on, and heating going from off to on ends the warning about the heaters.
private fun HomeUiState.withHome(home: HomeResponse): HomeUiState.Success =
    if (this is HomeUiState.Success) copy(
        data = home,
        connectionState = ConnectionState.Connected,
        switchOnFailed = switchOnFailed && !home.isHeatingOn(),
        switchOffWarning = if (data.isHeatingOff() && home.isHeatingOn()) null else switchOffWarning
    )
    else HomeUiState.Success(data = home)

private fun HomeUiState.Success.withHeatingActive(active: Boolean) =
    copy(data = data.copy(globalState = data.globalState.copy(heatingActive = FieldResult.Success(active))))

private fun HomeResponse.isHeatingOn() = globalState.heatingActive == FieldResult.Success(true)

private fun HomeResponse.isHeatingOff() = globalState.heatingActive == FieldResult.Success(false)
