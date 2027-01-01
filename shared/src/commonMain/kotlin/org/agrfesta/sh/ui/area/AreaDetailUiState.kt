package org.agrfesta.sh.ui.area

import org.agrfesta.sh.ui.api.Area
import org.agrfesta.sh.ui.api.FieldResult
import org.agrfesta.sh.ui.api.HeatingProfile
import org.agrfesta.sh.ui.api.TimeOfDay
import org.agrfesta.sh.ui.home.ConnectionState

/** A heater whose state is not known is there all the same. */
internal fun Area.hasHeater() = measurements.heating?.let { it.heaterOn != FieldResult.Success(null) } ?: false

sealed class ScheduleUiState {
    data object Loading : ScheduleUiState()
    data object Unavailable : ScheduleUiState()
    data class Loaded(
        val today: DaySchedule,
        // The span of today that contains the current time.
        val inProgress: ScheduleSpan,
        val otherDays: List<DaySchedule>,
        val nextChange: ScheduleChange?,
        // The time of today, as late as the clock that the ViewModel follows.
        val now: TimeOfDay,
    ) : ScheduleUiState()
}

sealed class ProfileUiState {
    data object Loading : ProfileUiState()
    data object Unavailable : ProfileUiState()
    data class Loaded(
        // In the order of the backend.
        val profiles: List<HeatingProfile>,
        // Null when the area follows no profile.
        val followed: HeatingProfile?,
        // A choice waits for the confirmation of the backend.
        val changing: Boolean = false,
        // The last choice was not confirmed.
        val changeFailed: Boolean = false,
    ) : ProfileUiState()
}

sealed class AreaDetailUiState {
    data object Loading : AreaDetailUiState()
    data class Error(val message: String) : AreaDetailUiState()
    data class Success(
        val area: Area,
        val heatingActive: FieldResult<Boolean>,
        val connectionState: ConnectionState,
        // Its reading and its failure never hide the values of the area.
        val schedule: ScheduleUiState,
        // Like the schedule, it never hides the rest of the detail.
        val profile: ProfileUiState,
        // When the target ends: only while the heating is active and the target is the one of the schedule.
        val targetUntil: ScheduleChange?,
    ) : AreaDetailUiState()
}
