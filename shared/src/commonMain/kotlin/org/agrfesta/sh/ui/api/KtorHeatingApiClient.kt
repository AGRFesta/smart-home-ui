package org.agrfesta.sh.ui.api

import io.ktor.client.HttpClient
import io.ktor.client.call.body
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

@Serializable
private data class HeatingEnabledRequest(val enabled: Boolean)

@Serializable
private data class HeatingEnabledResponse(
    val enabled: Boolean,
    // The backend omits the field when no heater failed.
    val failedHeaters: List<String> = emptyList(),
)

/** The request and the response have the same shape. */
@Serializable
private data class HeatingStrategyBody(val strategy: HeatingStrategy)

class KtorHeatingApiClient(
    private val baseUrl: String,
    private val httpClient: HttpClient = defaultCommandHttpClient(),
) : HeatingApiClient {
    override suspend fun setEnabled(token: String, enabled: Boolean): SetHeatingEnabledResult {
        val response = putCommand("/heating/enabled", token, HeatingEnabledRequest(enabled))
        return when (response.status) {
            HttpStatusCode.OK -> {
                val saved = response.body<HeatingEnabledResponse>()
                SetHeatingEnabledResult.Success(enabled = saved.enabled, failedHeaters = saved.failedHeaters)
            }
            HttpStatusCode.Unauthorized -> SetHeatingEnabledResult.Unauthorized
            else -> throw RuntimeException("Unexpected status: ${response.status}")
        }
    }

    override suspend fun setStrategy(token: String, strategy: HeatingStrategy): SetHeatingStrategyResult {
        val response = putCommand("/heating/strategy", token, HeatingStrategyBody(strategy))
        return when (response.status) {
            HttpStatusCode.OK -> SetHeatingStrategyResult.Success(response.body<HeatingStrategyBody>().strategy)
            HttpStatusCode.Unauthorized -> SetHeatingStrategyResult.Unauthorized
            else -> throw RuntimeException("Unexpected status: ${response.status}")
        }
    }

    override suspend fun fetchProfiles(token: String): HeatingProfilesResult {
        val response = httpClient.get("${baseUrl.removeSuffix("/")}/heating/profiles") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }
        return when (response.status) {
            HttpStatusCode.OK -> HeatingProfilesResult.Success(response.body())
            HttpStatusCode.Unauthorized -> HeatingProfilesResult.Unauthorized
            else -> throw RuntimeException("Unexpected status: ${response.status}")
        }
    }

    private suspend inline fun <reified T> putCommand(path: String, token: String, body: T): HttpResponse =
        httpClient.put("${baseUrl.removeSuffix("/")}$path") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(body)
        }
}
