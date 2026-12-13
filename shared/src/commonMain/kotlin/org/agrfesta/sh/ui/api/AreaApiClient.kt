package org.agrfesta.sh.ui.api

interface AreaApiClient {
    suspend fun fetchHeatingSchedule(token: String, areaId: String): HeatingScheduleResult
}
