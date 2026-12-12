package org.agrfesta.sh.ui.api

import io.kotest.matchers.shouldBe
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertFailsWith

class KtorHeatingApiClientTest {

    @Test
    fun `setEnabled sends the flag with the token and returns the saved flag without failed heaters`() = runTest {
        // Given
        var sentRequest: HttpRequestData? = null
        val mockEngine = MockEngine { request ->
            sentRequest = request
            respondJson("""{ "enabled": true }""")
        }
        val sut = testClient(mockEngine)

        // When
        val result = sut.setEnabled(token = "my-secret-token", enabled = true)

        // Then
        val request = checkNotNull(sentRequest) { "No request was sent" }
        request.method shouldBe HttpMethod.Put
        request.url.toString() shouldBe "http://test/heating/enabled"
        request.headers[HttpHeaders.Authorization] shouldBe "Bearer my-secret-token"
        request.body.contentType?.withoutParameters() shouldBe ContentType.Application.Json
        Json.parseToJsonElement(request.body.toByteArray().decodeToString()) shouldBe
            Json.parseToJsonElement("""{ "enabled": true }""")
        result shouldBe SetHeatingEnabledResult.Success(enabled = true, failedHeaters = emptyList())
    }

    @Test
    fun `setEnabled returns the heaters whose switch-off failed`() = runTest {
        // Given
        val failedHeater = "3f1c9a52-6a1e-4c0b-9d7e-2b8f4e1a7c60"
        val mockEngine = MockEngine {
            respondJson("""{ "enabled": false, "failedHeaters": ["$failedHeater"] }""")
        }
        val sut = testClient(mockEngine)

        // When
        val result = sut.setEnabled(token = "any-token", enabled = false)

        // Then
        result shouldBe SetHeatingEnabledResult.Success(enabled = false, failedHeaters = listOf(failedHeater))
    }

    @Test
    fun `setEnabled returns Unauthorized when server responds with 401`() = runTest {
        // Given
        val mockEngine = MockEngine { respond(content = "", status = HttpStatusCode.Unauthorized) }
        val sut = testClient(mockEngine)

        // When
        val result = sut.setEnabled(token = "invalid-token", enabled = true)

        // Then
        result shouldBe SetHeatingEnabledResult.Unauthorized
    }

    @Test
    fun `setEnabled throws RuntimeException when server responds with 500`() = runTest {
        // Given
        val mockEngine = MockEngine {
            respondJson("""{ "message": "Unable to save the heating.enabled flag" }""", status = HttpStatusCode.InternalServerError)
        }
        val sut = testClient(mockEngine)

        // When
        val exception = assertFailsWith<RuntimeException> { sut.setEnabled(token = "any-token", enabled = true) }

        // Then
        exception.message shouldBe "Unexpected status: 500 Internal Server Error"
    }

    @Test
    fun `setStrategy sends the strategy with the token and returns the saved one`() = runTest {
        // Given
        var sentRequest: HttpRequestData? = null
        val mockEngine = MockEngine { request ->
            sentRequest = request
            respondJson("""{ "strategy": "ECONOMY" }""")
        }
        val sut = testClient(mockEngine)

        // When
        val result = sut.setStrategy(token = "my-secret-token", strategy = HeatingStrategy.ECONOMY)

        // Then
        val request = checkNotNull(sentRequest) { "No request was sent" }
        request.method shouldBe HttpMethod.Put
        request.url.toString() shouldBe "http://test/heating/strategy"
        request.headers[HttpHeaders.Authorization] shouldBe "Bearer my-secret-token"
        request.body.contentType?.withoutParameters() shouldBe ContentType.Application.Json
        Json.parseToJsonElement(request.body.toByteArray().decodeToString()) shouldBe
            Json.parseToJsonElement("""{ "strategy": "ECONOMY" }""")
        result shouldBe SetHeatingStrategyResult.Success(strategy = HeatingStrategy.ECONOMY)
    }

    @Test
    fun `setStrategy returns Unauthorized when server responds with 401`() = runTest {
        // Given
        val mockEngine = MockEngine { respond(content = "", status = HttpStatusCode.Unauthorized) }
        val sut = testClient(mockEngine)

        // When
        val result = sut.setStrategy(token = "invalid-token", strategy = HeatingStrategy.ECONOMY)

        // Then
        result shouldBe SetHeatingStrategyResult.Unauthorized
    }

    @Test
    fun `setStrategy throws RuntimeException when server responds with 500`() = runTest {
        // Given
        val mockEngine = MockEngine {
            respondJson("""{ "message": "Unable to save the heating strategy" }""", status = HttpStatusCode.InternalServerError)
        }
        val sut = testClient(mockEngine)

        // When
        val exception = assertFailsWith<RuntimeException> {
            sut.setStrategy(token = "any-token", strategy = HeatingStrategy.ECONOMY)
        }

        // Then
        exception.message shouldBe "Unexpected status: 500 Internal Server Error"
    }
}

private fun MockRequestHandleScope.respondJson(body: String, status: HttpStatusCode = HttpStatusCode.OK) = respond(
    content = body,
    status = status,
    headers = headersOf(HttpHeaders.ContentType, "application/json")
)

private fun testClient(engine: MockEngine) = KtorHeatingApiClient(
    baseUrl = "http://test",
    httpClient = HttpClient(engine) {
        install(ContentNegotiation) { json() }
    }
)
