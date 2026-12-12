package org.agrfesta.sh.ui.api

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

internal val lenientJson = Json { ignoreUnknownKeys = true }

internal fun defaultHttpClient() = HttpClient {
    install(ContentNegotiation) {
        json(lenientJson)
    }
}

// A switch-off can take minutes to answer, longer than the default timeouts of the engines:
// the caller decides when to stop waiting.
internal fun defaultCommandHttpClient() = HttpClient {
    install(ContentNegotiation) {
        json(lenientJson)
    }
    install(HttpTimeout) {
        requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
        socketTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
    }
}

internal fun defaultStreamingHttpClient() = HttpClient()

class KtorHomeApiClient(
    private val baseUrl: String,
    private val httpClient: HttpClient = defaultHttpClient(),
) : HomeApiClient {
    override suspend fun fetchHome(token: String): HomeApiResult {
        return httpClient.prepareGet("${baseUrl.removeSuffix("/")}/home") {
            header(HttpHeaders.Authorization, "Bearer $token")
        }.execute { response ->
            when (response.status) {
                HttpStatusCode.OK -> HomeApiResult.Success(data = response.body())
                HttpStatusCode.Unauthorized -> HomeApiResult.Unauthorized
                else -> throw RuntimeException("Unexpected status: ${response.status}")
            }
        }
    }
}
