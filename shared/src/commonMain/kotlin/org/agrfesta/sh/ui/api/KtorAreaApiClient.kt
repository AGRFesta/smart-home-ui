package org.agrfesta.sh.ui.api

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.serialization.Serializable

/** The backend always sends the field: without it, the answer is not one that the app knows. */
@Serializable
private data class FollowedProfileResponse(val profileId: String?)

@Serializable
private data class FollowProfileRequest(val profileId: String)

class KtorAreaApiClient(
    private val baseUrl: String,
    private val httpClient: HttpClient = defaultCommandHttpClient(),
) : AreaApiClient {
    override suspend fun fetchHeatingSchedule(token: String, areaId: String): HeatingScheduleResult {
        val response = httpClient.get("${baseUrl.removeSuffix("/")}/areas/$areaId/heating-schedule") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }
        return when (response.status) {
            HttpStatusCode.OK -> HeatingScheduleResult.Success(response.body())
            HttpStatusCode.Unauthorized -> HeatingScheduleResult.Unauthorized
            HttpStatusCode.NotFound -> HeatingScheduleResult.AreaNotFound
            else -> throw RuntimeException("Unexpected status: ${response.status}")
        }
    }

    override suspend fun fetchHeatingProfile(token: String, areaId: String): AreaHeatingProfileResult {
        val response = httpClient.get("${baseUrl.removeSuffix("/")}/areas/$areaId/heating-profile") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }
        return when (response.status) {
            HttpStatusCode.OK ->
                AreaHeatingProfileResult.Success(response.body<FollowedProfileResponse>().profileId)
            HttpStatusCode.Unauthorized -> AreaHeatingProfileResult.Unauthorized
            else -> throw RuntimeException("Unexpected status: ${response.status}")
        }
    }

    override suspend fun followHeatingProfile(token: String, areaId: String, profileId: String): SetAreaHeatingProfileResult {
        val response = httpClient.put("${baseUrl.removeSuffix("/")}/areas/$areaId/heating-profile") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(FollowProfileRequest(profileId))
        }
        return response.toCommandResult()
    }

    private fun HttpResponse.toCommandResult(): SetAreaHeatingProfileResult = when (status) {
        HttpStatusCode.NoContent -> SetAreaHeatingProfileResult.Success
        HttpStatusCode.Unauthorized -> SetAreaHeatingProfileResult.Unauthorized
        else -> throw RuntimeException("Unexpected status: $status")
    }

    override suspend fun removeHeatingProfile(token: String, areaId: String): SetAreaHeatingProfileResult {
        val response = httpClient.delete("${baseUrl.removeSuffix("/")}/areas/$areaId/heating-profile") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }
        return response.toCommandResult()
    }
}
