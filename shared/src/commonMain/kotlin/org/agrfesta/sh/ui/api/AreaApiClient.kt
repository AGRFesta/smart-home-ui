package org.agrfesta.sh.ui.api

interface AreaApiClient {
    suspend fun fetchHeatingSchedule(token: String, areaId: String): HeatingScheduleResult
    suspend fun fetchHeatingProfile(token: String, areaId: String): AreaHeatingProfileResult
    suspend fun followHeatingProfile(token: String, areaId: String, profileId: String): SetAreaHeatingProfileResult
    suspend fun removeHeatingProfile(token: String, areaId: String): SetAreaHeatingProfileResult
}
