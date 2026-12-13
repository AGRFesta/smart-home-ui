package org.agrfesta.sh.ui

import org.agrfesta.sh.ui.api.AreaApiClient
import org.agrfesta.sh.ui.api.HeatingSchedule
import org.agrfesta.sh.ui.api.HeatingScheduleResult

class FakeAreaApiClient : AreaApiClient {
    val requestedAreas = mutableListOf<String>()

    override suspend fun fetchHeatingSchedule(token: String, areaId: String): HeatingScheduleResult {
        requestedAreas += areaId
        return HeatingScheduleResult.Success(HeatingSchedule(defaultTemperature = 18.0, intervals = emptyList()))
    }
}
