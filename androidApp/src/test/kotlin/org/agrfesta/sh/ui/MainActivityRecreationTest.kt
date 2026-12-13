package org.agrfesta.sh.ui

import android.os.Looper
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import java.time.Duration
import org.agrfesta.sh.ui.api.Area
import org.agrfesta.sh.ui.api.AreaMeasurements
import org.agrfesta.sh.ui.api.FieldResult
import org.agrfesta.sh.ui.api.GlobalState
import org.agrfesta.sh.ui.api.HeatingMeasurements
import org.agrfesta.sh.ui.api.HomeResponse
import org.agrfesta.sh.ui.api.SetHeatingEnabledResult
import org.agrfesta.sh.ui.api.TimeOfDay
import org.agrfesta.sh.ui.api.Weekday
import org.agrfesta.sh.ui.platform.WeekMoment
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Android recreates the activity on a rotation, and on a change of theme, font size or window size. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
@OptIn(ExperimentalTestApi::class)
class MainActivityRecreationTest {

    private val homeStream = FakeHomeStreamApiClient()
    private val heatingApiClient = FakeHeatingApiClient()
    private val switchedOffWithOneFailedHeater =
        SetHeatingEnabledResult.Success(enabled = false, failedHeaters = listOf("heater-uuid"))

    @get:Rule
    val composeRule = createEmptyComposeRule()

    @Before
    fun setUp() {
        MainActivity.dependencyFactory = {
            AppDependencies(
                tokenRepository = FakeTokenRepository(token = "test-token"),
                homeStreamApiClient = homeStream,
                heatingApiClient = heatingApiClient,
                areaApiClient = FakeAreaApiClient(),
                weekClock = { WeekMoment(Weekday.SATURDAY, TimeOfDay(9, 15)) },
            )
        }
    }

    @After
    fun tearDown() {
        MainActivity.dependencyFactory = null
    }

    @Test
    fun `should keep the last data and follow the stream when the activity is recreated`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            // Given
            homeStream.send(aHome(temperature = 19.5))
            waitForText("19.5°")

            // When
            scenario.recreate()

            // Then
            composeRule.onNodeWithText("Soggiorno").assertIsDisplayed()
            composeRule.onNodeWithText("19.5°").assertIsDisplayed()
            composeRule.onNodeWithTag("home_loading_indicator").assertDoesNotExist()

            // When
            homeStream.send(aHome(temperature = 20.0))

            // Then
            waitForText("20.0°")
        }
    }

    @Test
    fun `should keep the data and the reconnecting indicator when the activity is recreated without network`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            // Given
            homeStream.send(aHome(temperature = 19.5))
            waitForText("19.5°")
            homeStream.dropNetwork()
            waitFor(hasTestTag("reconnecting_indicator"))

            // When
            scenario.recreate()
            letTheAppRetryTheConnection()

            // Then
            composeRule.onNodeWithText("19.5°").assertIsDisplayed()
            composeRule.onNodeWithTag("reconnecting_indicator").assertIsDisplayed()
            composeRule.onNodeWithText("network down").assertDoesNotExist()

            // When
            homeStream.restoreNetwork()
            homeStream.send(aHome(temperature = 20.0))
            letTheAppRetryTheConnection()

            // Then
            waitForText("20.0°")
            composeRule.onNodeWithTag("reconnecting_indicator").assertDoesNotExist()
        }
    }

    @Test
    fun `should keep the switch-off confirmation open when the activity is recreated`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            // Given
            homeStream.send(aHome(heatingActive = true))
            waitFor(hasTestTag("heating_switch"))
            composeRule.onNodeWithTag("heating_switch").performClick()
            composeRule.onNodeWithText("Spegnere il riscaldamento?").assertIsDisplayed()

            // When
            scenario.recreate()

            // Then
            composeRule.onNodeWithText("Spegnere il riscaldamento?").assertIsDisplayed()
            heatingApiClient.setEnabledRequests.shouldBeEmpty()
        }
    }

    @Test
    fun `should keep waiting for the same switch-off request when the activity is recreated`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            // Given
            homeStream.send(aHome(heatingActive = true))
            switchHeatingOff()
            waitForText("Spegnimento in corso…")

            // When
            scenario.recreate()

            // Then
            composeRule.onNodeWithText("Spegnimento in corso…").assertIsDisplayed()
            heatingApiClient.setEnabledRequests shouldBe listOf(false)
        }
    }

    @Test
    fun `should keep the switch-off warning when the activity is recreated`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            // Given
            homeStream.send(aHome(heatingActive = true))
            heatingApiClient.setEnabledResult.complete(switchedOffWithOneFailedHeater)
            switchHeatingOff()
            waitForText("1 termosifone potrebbe essere ancora acceso")

            // When
            scenario.recreate()

            // Then
            composeRule.onNodeWithText("1 termosifone potrebbe essere ancora acceso").assertIsDisplayed()
            composeRule.onNodeWithText("Riprova").assertIsDisplayed()
        }
    }

    @Test
    fun `should show the switch-off warning when the backend responds after the activity is recreated`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            // Given
            homeStream.send(aHome(heatingActive = true))
            switchHeatingOff()
            waitForText("Spegnimento in corso…")

            // When
            scenario.recreate()
            heatingApiClient.setEnabledResult.complete(switchedOffWithOneFailedHeater)

            // Then
            waitForText("1 termosifone potrebbe essere ancora acceso")
            composeRule.onNodeWithText("Spegnimento in corso…").assertDoesNotExist()
        }
    }

    @Test
    fun `should keep the invalid token message when the activity is recreated`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            // Given
            homeStream.rejectToken()
            waitForText("Token non valido, inseriscine uno nuovo.")

            // When
            scenario.recreate()

            // Then
            composeRule.onNodeWithText("Token non valido, inseriscine uno nuovo.").assertIsDisplayed()
        }
    }

    @Test
    fun `should leave the app on back after a new login when the token was rejected twice`() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            // Given
            lateinit var retained: RetainedViewModels
            scenario.onActivity { retained = ViewModelProvider(it)[RetainedViewModels::class.java] }
            homeStream.rejectToken()
            waitForText("Token non valido, inseriscine uno nuovo.")
            homeStream.rejectToken()
            scenario.onActivity { retained.homeViewModel.connectStream() }
            composeRule.waitForIdle()

            // When
            homeStream.send(aHome(temperature = 19.5))
            scenario.onActivity { retained.authViewModel.saveToken("new-token") }
            waitForText("19.5°")

            // Then
            scenario.onActivity { activity ->
                withClue("back should leave the app, instead of returning to a leftover access screen") {
                    activity.onBackPressedDispatcher.hasEnabledCallbacks() shouldBe false
                }
            }
        }
    }

    private fun switchHeatingOff() {
        waitFor(hasTestTag("heating_switch"))
        composeRule.onNodeWithTag("heating_switch").performClick()
        composeRule.onNodeWithText("Spegni").performClick()
    }

    private fun letTheAppRetryTheConnection() {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(6))
    }

    private fun waitForText(text: String) = waitFor(hasText(text))

    private fun waitFor(matcher: SemanticsMatcher) {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun aHome(temperature: Double = 19.5, heatingActive: Boolean = true) = HomeResponse(
        globalState = GlobalState(
            heatingActive = FieldResult.Success(heatingActive),
            strategy = FieldResult.Success("COMFORT")
        ),
        areas = listOf(
            Area(
                id = "living-room",
                name = "Soggiorno",
                measurements = AreaMeasurements(
                    heating = HeatingMeasurements(currentTemperature = FieldResult.Success(temperature))
                )
            )
        )
    )
}
