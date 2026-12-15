package org.agrfesta.sh.ui.area

import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.agrfesta.sh.ui.api.Area
import org.agrfesta.sh.ui.api.AreaApiClient
import org.agrfesta.sh.ui.api.FieldResult
import org.agrfesta.sh.ui.api.HeatingSchedule
import org.agrfesta.sh.ui.api.HeatingScheduleResult
import org.agrfesta.sh.ui.home.HomeUiState
import org.agrfesta.sh.ui.platform.TokenRepository
import org.agrfesta.sh.ui.platform.WeekClock
import org.agrfesta.sh.ui.platform.WeekMoment

/**
 * Lives as long as the detail of one area stays open. The values of the area come from [homeUiState], so the
 * detail follows the stream of the dashboard without opening a second one.
 */
class AreaDetailViewModel(
    private val areaId: String,
    homeUiState: StateFlow<HomeUiState>,
    private val areaApiClient: AreaApiClient,
    private val tokenRepository: TokenRepository,
    private val clock: WeekClock,
    // Called when the backend rejects the token, or when there is none.
    private val onTokenRejected: () -> Unit,
    private val scope: CoroutineScope,
) {
    private val schedule = MutableStateFlow<ScheduleUiState>(ScheduleUiState.Loading)

    val uiState: StateFlow<AreaDetailUiState> = combine(homeUiState, schedule, ::toDetail)
        .stateIn(scope, SharingStarted.Eagerly, toDetail(homeUiState.value, schedule.value))

    private val _closeEvent = Channel<Unit>(Channel.CONFLATED)

    /** The area no longer exists. The event waits for a collector, as Android can be recreating the activity. */
    val closeEvent: Flow<Unit> = _closeEvent.receiveAsFlow()

    private var scheduleJob: Job? = null

    init {
        loadSchedule()
        scope.launch {
            homeUiState.collect { home ->
                if (home is HomeUiState.Success && home.data.areas.none { it.id == areaId }) _closeEvent.trySend(Unit)
            }
        }
    }

    fun retrySchedule() = loadSchedule()

    private fun loadSchedule() {
        if (scheduleJob?.isActive == true) return
        schedule.value = ScheduleUiState.Loading
        scheduleJob = scope.launch {
            val token = tokenRepository.getToken() ?: return@launch onTokenRejected()
            when (val result = scheduleOrNull(token)) {
                is HeatingScheduleResult.Success -> followClock(result.schedule)
                HeatingScheduleResult.Unauthorized -> onTokenRejected()
                HeatingScheduleResult.AreaNotFound -> _closeEvent.trySend(Unit)
                null -> schedule.value = ScheduleUiState.Unavailable
            }
        }
    }

    /** Returns null when the backend did not give, in time, an answer that the app knows. */
    private suspend fun scheduleOrNull(token: String): HeatingScheduleResult? =
        try {
            withTimeoutOrNull(SCHEDULE_TIMEOUT) { areaApiClient.fetchHeatingSchedule(token, areaId) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

    private suspend fun followClock(heatingSchedule: HeatingSchedule) {
        while (true) {
            schedule.value = heatingSchedule.at(clock.now())
            delay(CLOCK_PERIOD)
        }
    }

    private fun toDetail(home: HomeUiState, schedule: ScheduleUiState): AreaDetailUiState = when (home) {
        HomeUiState.Loading, HomeUiState.Unauthorized -> AreaDetailUiState.Loading
        is HomeUiState.Error -> AreaDetailUiState.Error(home.message)
        is HomeUiState.Success -> home.data.areas.find { it.id == areaId }?.let { area ->
            AreaDetailUiState.Success(
                area = area,
                heatingActive = home.data.globalState.heatingActive,
                connectionState = home.connectionState,
                schedule = schedule,
                targetUntil = targetUntil(area, home.data.globalState.heatingActive, schedule)
            )
        } ?: AreaDetailUiState.Loading
    }

    /** The schedule tells when the target ends only while it is the one that sets the target. */
    private fun targetUntil(area: Area, heatingActive: FieldResult<Boolean>, schedule: ScheduleUiState): ScheduleChange? {
        if (heatingActive != FieldResult.Success(true) || schedule !is ScheduleUiState.Loaded) return null
        val target = area.measurements.heating?.targetTemperature
        return if (target == FieldResult.Success(schedule.inProgress.temperature)) schedule.nextChange else null
    }

    companion object {
        // How late the span in progress can change.
        private val CLOCK_PERIOD = 10.seconds

        // The HTTP client has no timeout of its own, as the stream of the dashboard stays open.
        private val SCHEDULE_TIMEOUT = 15.seconds
    }
}

private fun HeatingSchedule.at(now: WeekMoment): ScheduleUiState.Loaded {
    val today = DaySchedule(now.day, spansOf(now.day))
    return ScheduleUiState.Loaded(
        today = today,
        inProgress = today.spans.first { now.time in it },
        otherDays = now.day.otherDays().map { DaySchedule(it, spansOf(it)) },
        nextChange = nextChangeAfter(now),
        now = now.time
    )
}
