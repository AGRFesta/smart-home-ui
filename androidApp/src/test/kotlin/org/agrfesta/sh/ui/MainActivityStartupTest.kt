package org.agrfesta.sh.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.kotest.matchers.shouldBe
import org.agrfesta.sh.ui.api.TimeOfDay
import org.agrfesta.sh.ui.api.Weekday
import org.agrfesta.sh.ui.platform.WeekMoment
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
@OptIn(ExperimentalTestApi::class)
class MainActivityStartupTest {

    private val fakeApiClient = FakeHomeStreamApiClient()

    @get:Rule
    val composeRule = createEmptyComposeRule()

    @After
    fun tearDown() {
        MainActivity.dependencyFactory = null
    }

    @Test
    fun `should not crash on startup when no token is stored`() {
        // Given
        MainActivity.dependencyFactory = {
            AppDependencies(
                tokenRepository = FakeTokenRepository(token = null),
                homeStreamApiClient = fakeApiClient,
                heatingApiClient = FakeHeatingApiClient(),
                areaApiClient = FakeAreaApiClient(),
                weekClock = { WeekMoment(Weekday.SATURDAY, TimeOfDay(9, 15)) },
            )
        }

        // When / Then
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.state shouldBe Lifecycle.State.RESUMED
        }
    }

    @Test
    fun `should display auth screen when no token is stored`() {
        // Given
        MainActivity.dependencyFactory = {
            AppDependencies(
                tokenRepository = FakeTokenRepository(token = null),
                homeStreamApiClient = fakeApiClient,
                heatingApiClient = FakeHeatingApiClient(),
                areaApiClient = FakeAreaApiClient(),
                weekClock = { WeekMoment(Weekday.SATURDAY, TimeOfDay(9, 15)) },
            )
        }

        // When / Then
        ActivityScenario.launch(MainActivity::class.java).use {
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithTag("auth_request_permission_button")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("auth_request_permission_button").assertIsDisplayed()
        }
    }

    @Test
    fun `should display the auth screen below the status bar`() {
        // Given
        val statusBarHeight = 60
        MainActivity.dependencyFactory = {
            AppDependencies(
                tokenRepository = FakeTokenRepository(token = "rejected-token"),
                homeStreamApiClient = fakeApiClient,
                heatingApiClient = FakeHeatingApiClient(),
                areaApiClient = FakeAreaApiClient(),
                weekClock = { WeekMoment(Weekday.SATURDAY, TimeOfDay(9, 15)) },
            )
        }
        fakeApiClient.rejectToken()

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithTag("auth_token_invalid_banner").fetchSemanticsNodes().isNotEmpty()
            }

            // When
            scenario.onActivity {
                val insets = WindowInsetsCompat.Builder()
                    .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, statusBarHeight, 0, 0))
                    .build()
                ViewCompat.dispatchApplyWindowInsets(it.window.decorView, insets)
            }

            // Then
            val message = composeRule.onNodeWithTag("auth_token_invalid_banner").fetchSemanticsNode()
            message.boundsInWindow.top shouldBe statusBarHeight.toFloat()
        }
    }

    @Test
    fun `should display home screen when a token is stored`() {
        // Given
        MainActivity.dependencyFactory = {
            AppDependencies(
                tokenRepository = FakeTokenRepository(token = "test-token"),
                homeStreamApiClient = fakeApiClient,
                heatingApiClient = FakeHeatingApiClient(),
                areaApiClient = FakeAreaApiClient(),
                weekClock = { WeekMoment(Weekday.SATURDAY, TimeOfDay(9, 15)) },
            )
        }

        // When / Then
        ActivityScenario.launch(MainActivity::class.java).use {
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithTag("home_loading_indicator")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("home_loading_indicator").assertIsDisplayed()
        }
    }
}
