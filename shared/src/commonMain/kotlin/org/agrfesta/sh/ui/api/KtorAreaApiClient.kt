package org.agrfesta.sh.ui.api

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode

class KtorAreaApiClient(
    private val baseUrl: String,
    private val httpClient: HttpClient = defaultHttpClient(),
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
}
