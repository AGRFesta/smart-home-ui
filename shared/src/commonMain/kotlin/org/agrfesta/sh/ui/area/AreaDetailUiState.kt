package org.agrfesta.sh.ui.area

import org.agrfesta.sh.ui.api.Area
import org.agrfesta.sh.ui.api.FieldResult
import org.agrfesta.sh.ui.api.TimeOfDay
import org.agrfesta.sh.ui.home.ConnectionState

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

sealed class AreaDetailUiState {
    data object Loading : AreaDetailUiState()
    data class Error(val message: String) : AreaDetailUiState()
    data class Success(
        val area: Area,
        val heatingActive: FieldResult<Boolean>,
        val connectionState: ConnectionState,
        // Its reading and its failure never hide the values of the area.
        val schedule: ScheduleUiState,
        // When the target ends: only while the heating is active and the target is the one of the schedule.
        val targetUntil: ScheduleChange?,
    ) : AreaDetailUiState()
}
