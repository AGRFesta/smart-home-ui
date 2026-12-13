package org.agrfesta.sh.ui.api

import io.kotest.matchers.shouldBe
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFailsWith

class KtorAreaApiClientTest {

    @Test
    fun `fetchHeatingSchedule reads the schedule of the area with the token`() = runTest {
        // Given
        var sentRequest: HttpRequestData? = null
        val mockEngine = MockEngine { request ->
            sentRequest = request
            respond(
                content = """
                    {
                      "defaultTemperature": 19.0,
                      "intervals": [
                        {
                          "temperature": 17.5,
                          "startTime": "23:00",
                          "endTime": "06:30",
                          "days": ["FRIDAY", "SATURDAY"]
                        }
                      ]
                    }
                """.trimIndent(),
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }
        val sut = testClient(mockEngine)

        // When
        val result = sut.fetchHeatingSchedule(token = "my-secret-token", areaId = "living-room-id")

        // Then
        val request = checkNotNull(sentRequest) { "No request was sent" }
        request.method shouldBe HttpMethod.Get
        request.url.toString() shouldBe "http://test/areas/living-room-id/heating-schedule"
        request.headers[HttpHeaders.Authorization] shouldBe "Bearer my-secret-token"
        result shouldBe HeatingScheduleResult.Success(
            HeatingSchedule(
                defaultTemperature = 19.0,
                intervals = listOf(
                    HeatingInterval(
                        temperature = 17.5,
                        startTime = TimeOfDay(23, 0),
                        endTime = TimeOfDay(6, 30),
                        days = listOf(Weekday.FRIDAY, Weekday.SATURDAY)
                    )
                )
            )
        )
    }

    @Test
    fun `fetchHeatingSchedule returns Unauthorized when the backend rejects the token`() = runTest {
        // Given
        val sut = testClient(MockEngine { respond(content = "", status = HttpStatusCode.Unauthorized) })

        // When
        val result = sut.fetchHeatingSchedule(token = "rejected-token", areaId = "any-area-id")

        // Then
        result shouldBe HeatingScheduleResult.Unauthorized
    }

    @Test
    fun `fetchHeatingSchedule returns AreaNotFound when the area does not exist`() = runTest {
        // Given
        val sut = testClient(MockEngine { respond(content = "", status = HttpStatusCode.NotFound) })

        // When
        val result = sut.fetchHeatingSchedule(token = "any-token", areaId = "deleted-area-id")

        // Then
        result shouldBe HeatingScheduleResult.AreaNotFound
    }

    @Test
    fun `fetchHeatingSchedule fails when the backend answers with any other status`() = runTest {
        // Given
        val sut = testClient(
            MockEngine { respond(content = "", status = HttpStatusCode.InternalServerError) }
        )

        // When
        val exception = assertFailsWith<RuntimeException> {
            sut.fetchHeatingSchedule(token = "any-token", areaId = "any-area-id")
        }

        // Then
        exception.message shouldBe "Unexpected status: 500 Internal Server Error"
    }
}

private fun testClient(engine: MockEngine) = KtorAreaApiClient(
    baseUrl = "http://test",
    httpClient = HttpClient(engine) {
        install(ContentNegotiation) { json() }
    }
)
