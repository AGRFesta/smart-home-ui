package org.agrfesta.sh.ui

import android.os.Bundle
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.kotest.matchers.shouldBe
import org.agrfesta.sh.ui.api.Area
import org.agrfesta.sh.ui.api.AreaMeasurements
import org.agrfesta.sh.ui.api.FieldResult
import org.agrfesta.sh.ui.api.GlobalState
import org.agrfesta.sh.ui.api.HeatingMeasurements
import org.agrfesta.sh.ui.api.HomeResponse
import org.agrfesta.sh.ui.api.TimeOfDay
import org.agrfesta.sh.ui.api.Weekday
import org.agrfesta.sh.ui.platform.WeekMoment
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config

/** What only Android does to the detail of an area: the recreation of the activity and the system back. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
@OptIn(ExperimentalTestApi::class)
class AreaDetailActivityTest {

    private val homeStream = FakeHomeStreamApiClient()
    private val areaApiClient = FakeAreaApiClient()

    @get:Rule
    val composeRule = createEmptyComposeRule()

    @Before
    fun setUp() {
        MainActivity.dependencyFactory = {
            AppDependencies(
                tokenRepository = FakeTokenRepository(token = "test-token"),
                homeStreamApiClient = homeStream,
                heatingApiClient = FakeHeatingApiClient(),
                areaApiClient = areaApiClient,
                weekClock = { WeekMoment(Weekday.SATURDAY, TimeOfDay(9, 15)) },
            )
        }
    }

    @After
    fun tearDown() {
        MainActivity.dependencyFactory = null
    }

    @Test
    fun `should keep the detail open with its data, without reading the schedule again, when the phone is rotated`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            // Given
            homeStream.send(aHome(temperature = 19.5))
            openTheDetail()

            // When
            scenario.recreate()

            // Then
            composeRule.onNodeWithText("Oggi, sabato").assertIsDisplayed()
            composeRule.onNodeWithText("Soggiorno").assertIsDisplayed()
            composeRule.onNodeWithText("19.5°").assertIsDisplayed()
            areaApiClient.requestedAreas shouldBe listOf("living-room")
        }
    }

    @Test
    fun `should return to the dashboard, and not leave the app, on the system back`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            // Given
            homeStream.send(aHome(temperature = 19.5))
            openTheDetail()

            // When
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }

            // Then
            waitFor(hasTestTag("heating_switch"))
            composeRule.onNodeWithText("Oggi, sabato").assertDoesNotExist()
            scenario.state shouldBe Lifecycle.State.RESUMED
        }
    }

    @Test
    fun `should return to the dashboard with one system back when the card was tapped twice in a row`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            // Given
            homeStream.send(aHome(temperature = 19.5))
            waitFor(hasText("Soggiorno"))
            val card = composeRule.onNodeWithText("Soggiorno").fetchSemanticsNode()
            val tap = checkNotNull(card.config[SemanticsActions.OnClick].action)
            composeRule.runOnIdle {
                tap()
                tap()
            }
            waitFor(hasText("Oggi, sabato"))

            // When
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }

            // Then
            waitFor(hasTestTag("heating_switch"))
            composeRule.onNodeWithText("Oggi, sabato").assertDoesNotExist()
        }
    }

    @Test
    fun `should connect to the stream and show the detail when the system reopens the app on it`() {
        // Given
        homeStream.send(aHome(temperature = 19.5))
        val savedState = Bundle()
        val closedBySystem = Robolectric.buildActivity(MainActivity::class.java).setup()
        openTheDetail()
        closedBySystem.pause().stop().saveInstanceState(savedState).destroy()

        // When
        homeStream.send(aHome(temperature = 20.0))
        val reopened = Robolectric.buildActivity(MainActivity::class.java).setup(savedState)

        // Then
        waitFor(hasText("Oggi, sabato"))
        composeRule.onNodeWithText("20.0°").assertIsDisplayed()
        reopened.pause().stop().destroy()
    }

    @Test
    fun `should keep the spans of another day open when the phone is rotated`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            // Given
            homeStream.send(aHome(temperature = 19.5))
            openTheDetail()
            composeRule.onNodeWithText("Lunedì").performScrollTo().performClick()
            composeRule.onAllNodes(hasTestTag("other_day_span")).fetchSemanticsNodes().size shouldBe 1

            // When
            scenario.recreate()

            // Then
            waitFor(hasText("Oggi, sabato"))
            composeRule.onAllNodes(hasTestTag("other_day_span")).fetchSemanticsNodes().size shouldBe 1
        }
    }

    @Test
    fun `should keep the confirmation of no profile open when the phone is rotated`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            // Given
            homeStream.send(aHome(temperature = 19.5))
            openTheDetail()
            composeRule.onNodeWithText("Lavoro").performClick()
            composeRule.onNodeWithText("Nessun profilo").performClick()
            composeRule.onNodeWithText("Non seguire nessun profilo?").assertIsDisplayed()

            // When
            scenario.recreate()

            // Then
            waitFor(hasText("Non seguire nessun profilo?"))
        }
    }

    private fun openTheDetail() {
        waitFor(hasText("Soggiorno"))
        composeRule.onNodeWithText("Soggiorno").performClick()
        waitFor(hasText("Oggi, sabato"))
    }

    private fun waitFor(matcher: SemanticsMatcher) {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun aHome(temperature: Double) = HomeResponse(
        globalState = GlobalState(
            heatingActive = FieldResult.Success(true),
            strategy = FieldResult.Success("COMFORT")
        ),
        areas = listOf(
            Area(
                id = "living-room",
                name = "Soggiorno",
                measurements = AreaMeasurements(
                    heating = HeatingMeasurements(
                        currentTemperature = FieldResult.Success(temperature),
                        targetTemperature = FieldResult.Success(18.0),
                        heaterOn = FieldResult.Success(false)
                    )
                )
            )
        )
    )
}
