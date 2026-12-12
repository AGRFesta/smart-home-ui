package org.agrfesta.sh.ui.api

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.header
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.serialization.Serializable

@Serializable
private data class HeatingEnabledRequest(val enabled: Boolean)

@Serializable
private data class HeatingEnabledResponse(
    val enabled: Boolean,
    // The backend omits the field when no heater failed.
    val failedHeaters: List<String> = emptyList(),
)

class KtorHeatingApiClient(
    private val baseUrl: String,
    private val httpClient: HttpClient = defaultCommandHttpClient(),
) : HeatingApiClient {
    override suspend fun setEnabled(token: String, enabled: Boolean): SetHeatingEnabledResult {
        val response = httpClient.put("${baseUrl.removeSuffix("/")}/heating/enabled") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(HeatingEnabledRequest(enabled))
        }
        return when (response.status) {
            HttpStatusCode.OK -> {
                val saved = response.body<HeatingEnabledResponse>()
                SetHeatingEnabledResult.Success(enabled = saved.enabled, failedHeaters = saved.failedHeaters)
            }
            HttpStatusCode.Unauthorized -> SetHeatingEnabledResult.Unauthorized
            else -> throw RuntimeException("Unexpected status: ${response.status}")
        }
    }
}
