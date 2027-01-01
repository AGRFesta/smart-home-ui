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
import io.kotest.assertions.withClue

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

    @Test
    fun `fetchHeatingProfile reads the profile that the area follows with the token, or none`() = runTest {
        // Given
        val sentRequests = mutableListOf<HttpRequestData>()
        val bodies = ArrayDeque(listOf("""{ "profileId": "work-id" }""", """{ "profileId": null }"""))
        val sut = testClient(MockEngine { request ->
            sentRequests += request
            respondJson(bodies.removeFirst())
        })

        // When
        val followed = sut.fetchHeatingProfile(token = "my-secret-token", areaId = "living-room-id")
        val none = sut.fetchHeatingProfile(token = "my-secret-token", areaId = "living-room-id")

        // Then
        val request = sentRequests.first()
        request.method shouldBe HttpMethod.Get
        request.url.toString() shouldBe "http://test/areas/living-room-id/heating-profile"
        request.headers[HttpHeaders.Authorization] shouldBe "Bearer my-secret-token"
        followed shouldBe AreaHeatingProfileResult.Success(profileId = "work-id")
        none shouldBe AreaHeatingProfileResult.Success(profileId = null)
    }

    @Test
    fun `fetchHeatingProfile returns Unauthorized when the backend rejects the token`() = runTest {
        // Given
        val sut = testClient(MockEngine { respond(content = "", status = HttpStatusCode.Unauthorized) })

        // When
        val result = sut.fetchHeatingProfile(token = "rejected-token", areaId = "any-area-id")

        // Then
        result shouldBe AreaHeatingProfileResult.Unauthorized
    }

    @Test
    fun `fetchHeatingProfile fails on any other status, and on an answer without the profile`() = runTest {
        // Given
        val cases = listOf(
            HttpStatusCode.NotFound to """{ "profileId": null }""",
            HttpStatusCode.InternalServerError to """{ "profileId": null }""",
            HttpStatusCode.OK to "{}"
        )

        cases.forEach { (status, body) ->
            withClue("$status $body") {
                val sut = testClient(MockEngine { respondJson(body, status) })

                // When / Then
                assertFailsWith<Exception> { sut.fetchHeatingProfile(token = "any-token", areaId = "any-area-id") }
            }
        }
    }

    @Test
    fun `followHeatingProfile sends the id of the profile with the token`() = runTest {
        // Given
        var sentRequest: HttpRequestData? = null
        val sut = testClient(MockEngine { request ->
            sentRequest = request
            respond(content = "", status = HttpStatusCode.NoContent)
        })

        // When
        val result = sut.followHeatingProfile(token = "my-secret-token", areaId = "living-room-id", profileId = "frost-id")

        // Then
        val request = checkNotNull(sentRequest) { "No request was sent" }
        request.method shouldBe HttpMethod.Put
        request.url.toString() shouldBe "http://test/areas/living-room-id/heating-profile"
        request.headers[HttpHeaders.Authorization] shouldBe "Bearer my-secret-token"
        request.body.contentType shouldBe ContentType.Application.Json
        Json.parseToJsonElement(request.body.toByteArray().decodeToString()) shouldBe
            Json.parseToJsonElement("""{ "profileId": "frost-id" }""")
        result shouldBe SetAreaHeatingProfileResult.Success
    }

    @Test
    fun `followHeatingProfile tells a rejected token from any other failure`() = runTest {
        // Given
        var status = HttpStatusCode.Unauthorized
        val sut = testClient(MockEngine { respond(content = "", status = status) })
        suspend fun answer() = sut.followHeatingProfile(token = "any-token", areaId = "any-area-id", profileId = "frost-id")

        // When / Then
        answer() shouldBe SetAreaHeatingProfileResult.Unauthorized
        listOf(HttpStatusCode.NotFound, HttpStatusCode.InternalServerError).forEach {
            status = it
            withClue(it) { assertFailsWith<RuntimeException> { answer() } }
        }
    }

    @Test
    fun `removeHeatingProfile asks for it with the token`() = runTest {
        // Given
        var sentRequest: HttpRequestData? = null
        val sut = testClient(MockEngine { request ->
            sentRequest = request
            respond(content = "", status = HttpStatusCode.NoContent)
        })

        // When
        val result = sut.removeHeatingProfile(token = "my-secret-token", areaId = "living-room-id")

        // Then
        val request = checkNotNull(sentRequest) { "No request was sent" }
        request.method shouldBe HttpMethod.Delete
        request.url.toString() shouldBe "http://test/areas/living-room-id/heating-profile"
        request.headers[HttpHeaders.Authorization] shouldBe "Bearer my-secret-token"
        result shouldBe SetAreaHeatingProfileResult.Success
    }

    @Test
    fun `removeHeatingProfile tells a rejected token from any other failure`() = runTest {
        // Given
        var status = HttpStatusCode.Unauthorized
        val sut = testClient(MockEngine { respond(content = "", status = status) })
        suspend fun answer() = sut.removeHeatingProfile(token = "any-token", areaId = "any-area-id")

        // When / Then
        answer() shouldBe SetAreaHeatingProfileResult.Unauthorized
        listOf(HttpStatusCode.NotFound, HttpStatusCode.InternalServerError).forEach {
            status = it
            withClue(it) { assertFailsWith<RuntimeException> { answer() } }
        }
    }
}

private fun MockRequestHandleScope.respondJson(body: String, status: HttpStatusCode = HttpStatusCode.OK) = respond(
    content = body,
    status = status,
    headers = headersOf(HttpHeaders.ContentType, "application/json")
)

private fun testClient(engine: MockEngine) = KtorAreaApiClient(
    baseUrl = "http://test",
    httpClient = HttpClient(engine) {
        install(ContentNegotiation) { json() }
    }
)
