package org.agrfesta.sh.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.ColorDrawable
import android.view.View
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.view.WindowCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.kotest.assertions.withClue
import io.kotest.matchers.floats.shouldBeGreaterThan
import io.kotest.matchers.floats.shouldBeLessThan
import io.kotest.matchers.shouldBe
import java.util.concurrent.CountDownLatch
import org.agrfesta.sh.ui.api.Area
import org.agrfesta.sh.ui.api.AreaMeasurements
import org.agrfesta.sh.ui.api.FieldResult
import org.agrfesta.sh.ui.api.GlobalState
import org.agrfesta.sh.ui.api.HeatingMeasurements
import org.agrfesta.sh.ui.api.HomeResponse
import org.agrfesta.sh.ui.api.TimeOfDay
import org.agrfesta.sh.ui.api.Weekday
import org.agrfesta.sh.ui.platform.TokenRepository
import org.agrfesta.sh.ui.platform.WeekMoment
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

/** The app is light or dark like the phone. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
@OptIn(ExperimentalTestApi::class)
class MainActivityThemeTest {

    private val homeStream = FakeHomeStreamApiClient()
    private val storageIsRead = CountDownLatch(1)
    private var tokenRepository: TokenRepository = FakeTokenRepository(token = "test-token")

    @get:Rule
    val composeRule = createEmptyComposeRule()

    @Before
    fun setUp() {
        MainActivity.dependencyFactory = {
            AppDependencies(
                tokenRepository = tokenRepository,
                homeStreamApiClient = homeStream,
                heatingApiClient = FakeHeatingApiClient(),
                areaApiClient = FakeAreaApiClient(),
                weekClock = { WeekMoment(Weekday.SATURDAY, TimeOfDay(9, 15)) },
            )
        }
        homeStream.send(aHome())
    }

    @After
    fun tearDown() {
        storageIsRead.countDown()
        MainActivity.dependencyFactory = null
    }

    @Test
    fun `should show a dark dashboard when the phone is in dark mode`() {
        // Given
        thePhoneIsInDarkMode()

        inTheApp { scenario ->
            // When
            waitFor(hasText("Soggiorno"))

            // Then
            scenario.background() shouldBe Brightness.DARK
        }
    }

    @Test
    fun `should show a light dashboard when the phone is in light mode`() {
        // Given
        thePhoneIsInLightMode()

        inTheApp { scenario ->
            // When
            waitFor(hasText("Soggiorno"))

            // Then
            scenario.background() shouldBe Brightness.LIGHT
        }
    }

    @Test
    fun `should show a dark area detail when the phone is in dark mode`() {
        // Given
        thePhoneIsInDarkMode()

        inTheApp { scenario ->
            // When
            openTheDetail()

            // Then
            scenario.background() shouldBe Brightness.DARK
        }
    }

    @Test
    fun `should show a light area detail when the phone is in light mode`() {
        // Given
        thePhoneIsInLightMode()

        inTheApp { scenario ->
            // When
            openTheDetail()

            // Then
            scenario.background() shouldBe Brightness.LIGHT
        }
    }

    @Test
    fun `should show a dark access screen when the phone is in dark mode`() {
        // Given
        thePhoneIsInDarkMode()
        tokenRepository = FakeTokenRepository(token = null)

        inTheApp { scenario ->
            // When
            waitFor(hasTestTag("auth_request_permission_button"))

            // Then
            scenario.background() shouldBe Brightness.DARK
        }
    }

    @Test
    fun `should show a light access screen when the phone is in light mode`() {
        // Given
        thePhoneIsInLightMode()
        tokenRepository = FakeTokenRepository(token = null)

        inTheApp { scenario ->
            // When
            waitFor(hasTestTag("auth_request_permission_button"))

            // Then
            scenario.background() shouldBe Brightness.LIGHT
        }
    }

    @Test
    fun `should show a dark initial wait when the phone is in dark mode`() {
        // Given
        thePhoneIsInDarkMode()
        tokenRepository = aStorageNotReadYet()

        inTheApp { scenario ->
            // When
            waitFor(hasTestTag("loading_indicator"))

            // Then
            scenario.background() shouldBe Brightness.DARK
        }
    }

    @Test
    fun `should show a light initial wait when the phone is in light mode`() {
        // Given
        thePhoneIsInLightMode()
        tokenRepository = aStorageNotReadYet()

        inTheApp { scenario ->
            // When
            waitFor(hasTestTag("loading_indicator"))

            // Then
            scenario.background() shouldBe Brightness.LIGHT
        }
    }

    @Test
    fun `should show a dark heating confirmation when the phone is in dark mode`() {
        // Given
        thePhoneIsInDarkMode()

        inTheApp {
            // When
            openTheHeatingConfirmation()

            // Then
            confirmationBackground() shouldBe Brightness.DARK
        }
    }

    @Test
    fun `should show a light heating confirmation when the phone is in light mode`() {
        // Given
        thePhoneIsInLightMode()

        inTheApp {
            // When
            openTheHeatingConfirmation()

            // Then
            confirmationBackground() shouldBe Brightness.LIGHT
        }
    }

    @Test
    fun `should keep the detail open and make it dark when the phone switches to dark mode`() {
        // Given
        thePhoneIsInLightMode()

        inTheApp { scenario ->
            openTheDetail()

            // When
            thePhoneIsInDarkMode()
            scenario.recreate()

            // Then
            composeRule.onNodeWithText("Soggiorno").assertIsDisplayed()
            composeRule.onNodeWithText("19.5°").assertIsDisplayed()
            composeRule.onNodeWithText("Oggi, sabato").assertIsDisplayed()
            scenario.background() shouldBe Brightness.DARK
        }
    }

    @Test
    fun `should open a dark window before the first frame when the phone is in dark mode`() {
        // Given
        thePhoneIsInDarkMode()

        // When
        val window = emptyWindowColor()

        // Then
        window shouldBe Brightness.DARK
    }

    @Test
    fun `should open a light window before the first frame when the phone is in light mode`() {
        // Given
        thePhoneIsInLightMode()

        // When
        val window = emptyWindowColor()

        // Then
        window shouldBe Brightness.LIGHT
    }

    @Test
    fun `should ask for light system bar icons when the phone is in dark mode`() {
        // Given
        thePhoneIsInDarkMode()

        inTheApp { scenario ->
            // When
            waitFor(hasText("Soggiorno"))

            // Then
            scenario.darkSystemBarIcons() shouldBe listOf(false, false)
        }
    }

    @Test
    fun `should ask for dark system bar icons when the phone is in light mode`() {
        // Given
        thePhoneIsInLightMode()

        inTheApp { scenario ->
            // When
            waitFor(hasText("Soggiorno"))

            // Then
            scenario.darkSystemBarIcons() shouldBe listOf(true, true)
        }
    }

    private fun thePhoneIsInDarkMode() = RuntimeEnvironment.setQualifiers("+night")

    private fun thePhoneIsInLightMode() = RuntimeEnvironment.setQualifiers("+notnight")

    private fun inTheApp(test: (ActivityScenario<MainActivity>) -> Unit) {
        ActivityScenario.launch(MainActivity::class.java).use(test)
    }

    private fun aStorageNotReadYet() = object : TokenRepository by FakeTokenRepository(token = "test-token") {
        override fun hasToken(): Boolean {
            storageIsRead.await()
            return true
        }
    }

    private fun openTheDetail() {
        waitFor(hasText("Soggiorno"))
        composeRule.onNodeWithText("Soggiorno").performClick()
        waitFor(hasText("Oggi, sabato"))
        composeRule.waitForIdle()
    }

    private fun openTheHeatingConfirmation() {
        waitFor(hasTestTag("heating_switch"))
        composeRule.onNodeWithTag("heating_switch").performClick()
        waitFor(hasText("Spegnere il riscaldamento?"))
    }

    private fun waitFor(matcher: SemanticsMatcher) {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** The colour on the left edge of the screen, at half height: no content is drawn there. */
    private fun ActivityScenario<MainActivity>.background(): Color {
        lateinit var root: View
        onActivity { root = it.window.decorView }
        return root.colorAt(x = 0, y = root.height / 2)
    }

    /** The colour next to the title of the dialog, which has its own window. */
    private fun confirmationBackground(): Color {
        val title = composeRule.onNodeWithText("Spegnere il riscaldamento?").fetchSemanticsNode().boundsInWindow
        val root = checkNotNull(ShadowDialog.getLatestDialog().window).decorView
        return root.colorAt(x = title.left.toInt() - 2, y = title.center.y.toInt())
    }

    /** Status bar and navigation bar. */
    private fun ActivityScenario<MainActivity>.darkSystemBarIcons(): List<Boolean> {
        lateinit var dark: List<Boolean>
        onActivity {
            val bars = WindowCompat.getInsetsController(it.window, it.window.decorView)
            dark = listOf(bars.isAppearanceLightStatusBars, bars.isAppearanceLightNavigationBars)
        }
        return dark
    }

    private fun View.colorAt(x: Int, y: Int): Color {
        var color = Color.Unspecified
        composeRule.runOnIdle {
            val screen = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            draw(Canvas(screen))
            color = Color(screen.getPixel(x, y))
        }
        return color
    }

    /** The colour that Android paints while the app starts, before the app draws anything. */
    private fun emptyWindowColor(): Color {
        val activity = Robolectric.buildActivity(MainActivity::class.java).get()
        val attributes = activity.theme.obtainStyledAttributes(intArrayOf(android.R.attr.windowBackground))
        return attributes.use { Color((it.getDrawable(0) as ColorDrawable).color) }
    }

    private enum class Brightness { LIGHT, DARK }

    private infix fun Color.shouldBe(expected: Brightness) = withClue("luminance of the background") {
        when (expected) {
            Brightness.DARK -> luminance() shouldBeLessThan 0.1f
            Brightness.LIGHT -> luminance() shouldBeGreaterThan 0.7f
        }
    }

    private fun aHome() = HomeResponse(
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
                        currentTemperature = FieldResult.Success(19.5),
                        targetTemperature = FieldResult.Success(21.0),
                        heaterOn = FieldResult.Success(false)
                    )
                )
            )
        )
    )
}
