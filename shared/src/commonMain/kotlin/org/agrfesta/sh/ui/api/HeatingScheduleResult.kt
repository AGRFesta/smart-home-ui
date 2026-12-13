package org.agrfesta.sh.ui.api

sealed class HeatingScheduleResult {
    data class Success(val schedule: HeatingSchedule) : HeatingScheduleResult()
    data object Unauthorized : HeatingScheduleResult()
    data object AreaNotFound : HeatingScheduleResult()
}
