package org.agrfesta.sh.ui

import org.agrfesta.sh.ui.api.AreaApiClient
import org.agrfesta.sh.ui.api.AreaHeatingProfileResult
import org.agrfesta.sh.ui.api.HeatingSchedule
import org.agrfesta.sh.ui.api.HeatingScheduleResult
import org.agrfesta.sh.ui.api.SetAreaHeatingProfileResult

/** Every area follows the profile "work" of [FakeHeatingApiClient]. */
class FakeAreaApiClient : AreaApiClient {
    val requestedAreas = mutableListOf<String>()

    override suspend fun fetchHeatingSchedule(token: String, areaId: String): HeatingScheduleResult {
        requestedAreas += areaId
        return HeatingScheduleResult.Success(HeatingSchedule(defaultTemperature = 18.0, intervals = emptyList()))
    }

    override suspend fun fetchHeatingProfile(token: String, areaId: String): AreaHeatingProfileResult =
        AreaHeatingProfileResult.Success(profileId = "work")

    override suspend fun followHeatingProfile(
        token: String,
        areaId: String,
        profileId: String,
    ): SetAreaHeatingProfileResult = SetAreaHeatingProfileResult.Success

    override suspend fun removeHeatingProfile(token: String, areaId: String): SetAreaHeatingProfileResult =
        SetAreaHeatingProfileResult.Success
}
