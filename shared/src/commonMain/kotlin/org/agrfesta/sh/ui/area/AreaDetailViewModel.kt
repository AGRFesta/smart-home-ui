package org.agrfesta.sh.ui.area

import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.agrfesta.sh.ui.api.Area
import org.agrfesta.sh.ui.api.AreaApiClient
import org.agrfesta.sh.ui.api.AreaHeatingProfileResult
import org.agrfesta.sh.ui.api.FieldResult
import org.agrfesta.sh.ui.api.HeatingApiClient
import org.agrfesta.sh.ui.api.HeatingProfile
import org.agrfesta.sh.ui.api.HeatingProfilesResult
import org.agrfesta.sh.ui.api.HeatingSchedule
import org.agrfesta.sh.ui.api.HeatingScheduleResult
import org.agrfesta.sh.ui.api.HomeResponse
import org.agrfesta.sh.ui.api.SetAreaHeatingProfileResult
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
    // Every event of the stream, also when it repeats the values of the previous one.
    private val homeUpdates: Flow<HomeResponse>,
    private val areaApiClient: AreaApiClient,
    private val heatingApiClient: HeatingApiClient,
    private val tokenRepository: TokenRepository,
    private val clock: WeekClock,
    // Called when the backend rejects the token, or when there is none.
    private val onTokenRejected: () -> Unit,
    private val scope: CoroutineScope,
) {
    private val schedule = MutableStateFlow<ScheduleUiState>(ScheduleUiState.Loading)
    private val profile = MutableStateFlow<ProfileUiState>(ProfileUiState.Loading)

    val uiState: StateFlow<AreaDetailUiState> = combine(homeUiState, schedule, profile, ::toDetail)
        .stateIn(scope, SharingStarted.Eagerly, toDetail(homeUiState.value, schedule.value, profile.value))

    private val _closeEvent = Channel<Unit>(Channel.CONFLATED)

    /** The area no longer exists. The event waits for a collector, as Android can be recreating the activity. */
    val closeEvent: Flow<Unit> = _closeEvent.receiveAsFlow()

    private var scheduleJob: Job? = null
    private var profileJob: Job? = null
    private var tokenRejected = false

    // The backend may have applied a choice that it did not confirm: what the area follows is uncertain until the next
    // confirmation.
    private var followedUncertain = false

    init {
        loadSchedule()
        loadProfile()
        scope.launch {
            homeUiState.collect { home ->
                if (home is HomeUiState.Success && home.data.areas.none { it.id == areaId }) _closeEvent.trySend(Unit)
            }
        }
    }

    fun retrySchedule() {
        if (scheduleJob?.isActive != true) loadSchedule()
    }

    fun retryProfile() = loadProfile()

    /** With a null [profileId] the area follows no profile. */
    fun chooseProfile(profileId: String?) {
        dismissProfileFailure()
        val current = profile.value as? ProfileUiState.Loaded ?: return
        if (current.changing || (current.followed?.id == profileId && !followedUncertain)) return
        profile.value = current.copy(changing = true)
        scope.launch {
            val token = tokenRepository.getToken() ?: return@launch rejectToken()
            val result = answerOrNull {
                if (profileId == null) areaApiClient.removeHeatingProfile(token, areaId)
                else areaApiClient.followHeatingProfile(token, areaId, profileId)
            }
            when (result) {
                SetAreaHeatingProfileResult.Success -> {
                    followedUncertain = false
                    profile.value = current.copy(followed = current.profiles.find { it.id == profileId })
                    if (profileId == null) awaitOwnSchedule() else loadSchedule()
                }
                SetAreaHeatingProfileResult.Unauthorized -> rejectToken()
                null -> {
                    followedUncertain = true
                    profile.value = current.copy(changeFailed = true)
                }
            }
        }
    }

    fun dismissProfileFailure() {
        profile.update { if (it is ProfileUiState.Loaded) it.copy(changeFailed = false) else it }
    }

    private fun loadSchedule() = startSchedule { readSchedule() }

    /**
     * An area without a profile can have a schedule of its own, and only a target of the stream tells it: without one
     * the backend answers with a default schedule, which would look like a real one.
     */
    private fun awaitOwnSchedule() = startSchedule {
        homeUpdates.first { home -> home.areas.find { it.id == areaId }.hasTarget() }
        readSchedule()
    }

    /** The last [load] gives the schedule in view: the previous one ends, whatever it was doing. */
    private fun startSchedule(load: suspend () -> Unit) {
        scheduleJob?.cancel()
        schedule.value = ScheduleUiState.Loading
        scheduleJob = scope.launch { load() }
    }

    private suspend fun readSchedule() {
        val token = tokenRepository.getToken() ?: return rejectToken()
        when (val result = answerOrNull { areaApiClient.fetchHeatingSchedule(token, areaId) }) {
            is HeatingScheduleResult.Success -> followClock(result.schedule)
            HeatingScheduleResult.Unauthorized -> rejectToken()
            HeatingScheduleResult.AreaNotFound -> _closeEvent.trySend(Unit)
            null -> schedule.value = ScheduleUiState.Unavailable
        }
    }

    private fun loadProfile() {
        if (profileJob?.isActive == true) return
        profile.value = ProfileUiState.Loading
        profileJob = scope.launch {
            val token = tokenRepository.getToken() ?: return@launch rejectToken()
            profile.value = readProfile(token)
        }
    }

    /** The two readings are independent: one that fails, or never answers, does not hide the rejection of the other. */
    private suspend fun readProfile(token: String): ProfileUiState = coroutineScope {
        val followed = async {
            answerOrNull { areaApiClient.fetchHeatingProfile(token, areaId) }
                .also { if (it == AreaHeatingProfileResult.Unauthorized) rejectToken() }
        }
        val all = async {
            answerOrNull { heatingApiClient.fetchProfiles(token) }
                .also { if (it == HeatingProfilesResult.Unauthorized) rejectToken() }
        }
        val followedResult = followed.await()
        val allResult = all.await()
        when {
            followedResult == null || allResult == null -> ProfileUiState.Unavailable
            followedResult is AreaHeatingProfileResult.Success && allResult is HeatingProfilesResult.Success ->
                toLoaded(followedId = followedResult.profileId, profiles = allResult.profiles)
            else -> ProfileUiState.Loading
        }
    }

    private fun toLoaded(followedId: String?, profiles: List<HeatingProfile>): ProfileUiState {
        val followed = profiles.find { it.id == followedId }
        // Created between the two readings: the app does not know its name.
        return if (followedId != null && followed == null) ProfileUiState.Unavailable
        else ProfileUiState.Loaded(profiles = profiles, followed = followed)
    }

    /** More than one request can be rejected, but the access is asked for once. */
    private fun rejectToken() {
        if (tokenRejected) return
        tokenRejected = true
        onTokenRejected()
    }

    /** Returns null when the backend did not give, in time, an answer that the app knows. */
    private suspend fun <T : Any> answerOrNull(request: suspend () -> T): T? =
        try {
            withTimeoutOrNull(ANSWER_TIMEOUT) { request() }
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

    private fun toDetail(
        home: HomeUiState,
        schedule: ScheduleUiState,
        profile: ProfileUiState,
    ): AreaDetailUiState = when (home) {
        HomeUiState.Loading, HomeUiState.Unauthorized -> AreaDetailUiState.Loading
        is HomeUiState.Error -> AreaDetailUiState.Error(home.message)
        is HomeUiState.Success -> home.data.areas.find { it.id == areaId }?.let { area ->
            AreaDetailUiState.Success(
                area = area,
                heatingActive = home.data.globalState.heatingActive,
                connectionState = home.connectionState,
                schedule = schedule,
                profile = profile,
                targetUntil = targetUntil(area, home.data.globalState.heatingActive, schedule)
            )
        } ?: AreaDetailUiState.Loading
    }

    /** The schedule tells when the target ends only while it is the one that sets the target, and a heater follows it. */
    private fun targetUntil(area: Area, heatingActive: FieldResult<Boolean>, schedule: ScheduleUiState): ScheduleChange? {
        if (heatingActive != FieldResult.Success(true) || schedule !is ScheduleUiState.Loaded) return null
        if (!area.hasHeater()) return null
        val target = area.measurements.heating?.targetTemperature
        return if (target == FieldResult.Success(schedule.inProgress.temperature)) schedule.nextChange else null
    }

    companion object {
        // How late the span in progress can change.
        private val CLOCK_PERIOD = 10.seconds

        // The HTTP clients have no request timeout of their own: the deadline is decided here.
        private val ANSWER_TIMEOUT = 15.seconds
    }
}

private fun Area?.hasTarget(): Boolean {
    val target = this?.measurements?.heating?.targetTemperature
    return target is FieldResult.Success && target.value != null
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
