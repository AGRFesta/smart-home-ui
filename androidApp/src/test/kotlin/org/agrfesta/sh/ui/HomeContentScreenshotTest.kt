package org.agrfesta.sh.ui

import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.agrfesta.sh.ui.api.Area
import org.agrfesta.sh.ui.api.AreaMeasurements
import org.agrfesta.sh.ui.api.FieldResult
import org.agrfesta.sh.ui.api.GlobalState
import org.agrfesta.sh.ui.api.HeatingMeasurements
import org.agrfesta.sh.ui.api.HeatingStrategy
import org.agrfesta.sh.ui.api.HomeResponse
import org.agrfesta.sh.ui.api.HumidityMeasurements
import org.agrfesta.sh.ui.home.ConnectionState
import org.agrfesta.sh.ui.home.HomeContent
import org.agrfesta.sh.ui.home.HomeUiState
import org.agrfesta.sh.ui.home.SwitchOffWarning
import org.agrfesta.sh.ui.theme.PikestaTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "port-xxhdpi")
@OptIn(ExperimentalTestApi::class)
class HomeContentScreenshotTest {

    @Test
    fun homeContent_loading() = runComposeUiTest {
        setContent {
            PikestaTheme { Surface { HomeContent(uiState = HomeUiState.Loading) } }
        }
        onRoot().captureRoboImage()
    }

    @Test
    fun homeContent_error() = runComposeUiTest {
        setContent {
            PikestaTheme { Surface { HomeContent(uiState = HomeUiState.Error("Network error")) } }
        }
        onRoot().captureRoboImage()
    }

    @Test
    fun homeContent_reconnecting() = runComposeUiTest {
        val uiState = HomeUiState.Success(
            data = HomeResponse(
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
                                currentTemperature = FieldResult.Success(21.5)
                            ),
                            humidity = HumidityMeasurements(
                                relative = FieldResult.Success(0.55)
                            )
                        )
                    )
                )
            ),
            connectionState = ConnectionState.Reconnecting
        )
        setContent {
            PikestaTheme { Surface { HomeContent(uiState = uiState) } }
        }
        onRoot().captureRoboImage()
    }

    @Test
    fun homeContent_success_withActiveAlerts() = runComposeUiTest {
        val measurements = AreaMeasurements(
            heating = HeatingMeasurements(currentTemperature = FieldResult.Success(21.5)),
            humidity = HumidityMeasurements(relative = FieldResult.Success(0.55))
        )
        val uiState = HomeUiState.Success(
            data = HomeResponse(
                globalState = GlobalState(
                    heatingActive = FieldResult.Success(true),
                    strategy = FieldResult.Success("COMFORT")
                ),
                areas = listOf(
                    Area(
                        id = "living-room",
                        name = "Soggiorno",
                        measurements = measurements,
                        activeAlerts = FieldResult.Success(listOf("BATTERY_LOW"))
                    ),
                    Area(
                        id = "kitchen",
                        name = "Cucina",
                        measurements = measurements,
                        activeAlerts = FieldResult.Success(listOf("BATTERY_LOW", "UNREACHABLE"))
                    ),
                    Area(
                        id = "bedroom",
                        name = "Camera",
                        measurements = measurements,
                        activeAlerts = FieldResult.Failure("alert store unavailable")
                    )
                )
            )
        )
        setContent {
            PikestaTheme { Surface { HomeContent(uiState = uiState) } }
        }
        onRoot().captureRoboImage()
    }

    @Test
    fun homeContent_success() = runComposeUiTest {
        val uiState = HomeUiState.Success(
            data = HomeResponse(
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
                                currentTemperature = FieldResult.Success(21.5)
                            ),
                            humidity = HumidityMeasurements(
                                relative = FieldResult.Success(0.55)
                            )
                        )
                    )
                )
            )
        )
        setContent {
            PikestaTheme { Surface { HomeContent(uiState = uiState) } }
        }
        onRoot().captureRoboImage()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-port-xxhdpi")
    fun homeContent_targetTemperature() = runComposeUiTest {
        setContent {
            PikestaTheme { Surface { HomeContent(uiState = targetTemperatureUiState) } }
        }
        onRoot().captureRoboImage()
    }

    // E3 of #51: nothing of an area is cut on a narrow phone with the largest system font.
    @Test
    @Config(qualifiers = "w320dp-h640dp-port-xxhdpi")
    fun homeContent_narrowScreen_largeFont() = runComposeUiTest {
        val guestRoom = anArea("Camera degli ospiti", FieldResult.Success(19.75), FieldResult.Success(21.25))
            .copy(activeAlerts = FieldResult.Success(listOf("BATTERY_LOW", "UNREACHABLE")))
        val uiState = homeWithHeating(true).let { it.copy(data = it.data.copy(areas = listOf(guestRoom))) }
        setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 2f)) {
                PikestaTheme { Surface { HomeContent(uiState = uiState) } }
            }
        }
        onRoot().captureRoboImage()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-port-xxhdpi")
    fun homeContent_heaterOn() = captureHeaterOn()

    @Test
    @Config(qualifiers = "w360dp-h640dp-port-night-xxhdpi")
    fun homeContent_heaterOn_dark() = captureHeaterOn()

    @Test
    @Config(qualifiers = "w320dp-h1000dp-port-xxhdpi")
    fun homeContent_heaterOn_largeFont() = captureHeaterOn(fontScale = 2f)

    // Each case of the heater: on, on with alerts and above the target, not known like the alerts, off below the target.
    private fun captureHeaterOn(fontScale: Float = 1f) = runComposeUiTest {
        val twoAlerts = FieldResult.Success(listOf("BATTERY_LOW", "UNREACHABLE"))
        val areas = listOf(
            anArea("Soggiorno", FieldResult.Success(19.5), FieldResult.Success(21.0), FieldResult.Success(true)),
            anArea("Bagno", FieldResult.Success(21.0), FieldResult.Success(20.0), FieldResult.Success(true))
                .copy(activeAlerts = twoAlerts),
            anArea("Cucina", FieldResult.Success(19.5), FieldResult.Success(21.0), FieldResult.Failure("error"))
                .copy(activeAlerts = FieldResult.Failure("error")),
            anArea("Camera", FieldResult.Success(19.5), FieldResult.Success(20.0), FieldResult.Success(false))
        )
        val uiState = homeWithHeating(true).let { it.copy(data = it.data.copy(areas = areas)) }
        setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                PikestaTheme { Surface { HomeContent(uiState = uiState) } }
            }
        }
        onRoot().captureRoboImage()
    }

    // A phone in landscape: one column, at most 600 dp wide and centred.
    @Test
    @Config(qualifiers = "w800dp-h360dp-land-xxhdpi")
    fun homeContent_wideScreen() = runComposeUiTest {
        setContent {
            PikestaTheme { Surface { HomeContent(uiState = targetTemperatureUiState) } }
        }
        onRoot().captureRoboImage()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-port-xxhdpi")
    fun homeContent_heatingOff() = runComposeUiTest {
        setContent {
            PikestaTheme { Surface { HomeContent(uiState = homeWithHeating(false)) } }
        }
        onRoot().captureRoboImage()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-port-xxhdpi")
    fun homeContent_switchingOff() = runComposeUiTest {
        val uiState = homeWithHeating(true).copy(pendingHeatingEnabled = false)
        setContent {
            PikestaTheme { Surface { HomeContent(uiState = uiState) } }
        }
        onRoot().captureRoboImage()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-port-xxhdpi")
    fun homeContent_switchOffIncomplete() = runComposeUiTest {
        val uiState = homeWithHeating(false)
            .copy(switchOffWarning = SwitchOffWarning.HeatersNotConfirmed(count = 1))
        setContent {
            PikestaTheme { Surface { HomeContent(uiState = uiState) } }
        }
        onRoot().captureRoboImage()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-port-xxhdpi")
    fun homeContent_switchOnFailed() = runComposeUiTest {
        val uiState = homeWithHeating(false).copy(switchOnFailed = true)
        setContent {
            PikestaTheme { Surface { HomeContent(uiState = uiState) } }
        }
        onRoot().captureRoboImage()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-port-xxhdpi")
    fun homeContent_noStrategy() = runComposeUiTest {
        setContent {
            PikestaTheme { Surface { HomeContent(uiState = homeWithHeating(true, strategy = null)) } }
        }
        onRoot().captureRoboImage()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-port-xxhdpi")
    fun homeContent_changingStrategy() = runComposeUiTest {
        val uiState = homeWithHeating(true).copy(pendingStrategy = HeatingStrategy.ECONOMY)
        setContent {
            PikestaTheme { Surface { HomeContent(uiState = uiState) } }
        }
        onRoot().captureRoboImage()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-port-xxhdpi")
    fun homeContent_strategyChangeFailed() = runComposeUiTest {
        val uiState = homeWithHeating(true).copy(failedStrategy = HeatingStrategy.ECONOMY)
        setContent {
            PikestaTheme { Surface { HomeContent(uiState = uiState) } }
        }
        onRoot().captureRoboImage()
    }

    // The alert and a value not available have two different icons, as they can be on the same card.
    @Test
    @Config(qualifiers = "w360dp-h640dp-port-xxhdpi")
    fun homeContent_unreadableValues() = runComposeUiTest {
        val unreadable = Area(
            id = "living-room",
            name = "Soggiorno",
            measurements = AreaMeasurements(
                heating = HeatingMeasurements(
                    currentTemperature = FieldResult.Failure("error"),
                    targetTemperature = FieldResult.Failure("error")
                ),
                humidity = HumidityMeasurements(relative = FieldResult.Failure("error"))
            ),
            activeAlerts = FieldResult.Success(listOf("BATTERY_LOW"))
        )
        val absent = Area(
            id = "cellar",
            name = "Cantina",
            measurements = AreaMeasurements(
                heating = HeatingMeasurements(
                    currentTemperature = FieldResult.Success(null),
                    targetTemperature = FieldResult.Success(null)
                ),
                humidity = HumidityMeasurements(relative = FieldResult.Success(null))
            ),
            activeAlerts = FieldResult.Failure("alert store unavailable")
        )
        val uiState = HomeUiState.Success(
            data = HomeResponse(
                globalState = GlobalState(
                    heatingActive = FieldResult.Success(true),
                    strategy = FieldResult.Failure("error")
                ),
                areas = listOf(unreadable, absent)
            )
        )
        setContent {
            PikestaTheme { Surface { HomeContent(uiState = uiState) } }
        }
        onRoot().captureRoboImage()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-port-night-xxhdpi")
    fun homeContent_dark() = runComposeUiTest {
        val uiState = targetTemperatureUiState.let { home ->
            val alerts = listOf(
                FieldResult.Success(listOf("BATTERY_LOW", "UNREACHABLE")),
                FieldResult.Success(emptyList()),
                FieldResult.Failure("alert store unavailable"),
                FieldResult.Success(listOf("BATTERY_LOW")),
                FieldResult.Success(emptyList())
            )
            val areas = home.data.areas.zip(alerts) { area, activeAlerts -> area.copy(activeAlerts = activeAlerts) }
            home.copy(data = home.data.copy(areas = areas), connectionState = ConnectionState.Reconnecting)
        }
        setContent {
            PikestaTheme { Surface { HomeContent(uiState = uiState) } }
        }
        onRoot().captureRoboImage()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-port-xxhdpi")
    fun homeContent_heatingConfirmation() = captureHeatingConfirmation()

    @Test
    @Config(qualifiers = "w360dp-h640dp-port-night-xxhdpi")
    fun homeContent_heatingConfirmation_dark() = captureHeatingConfirmation()

    private fun captureHeatingConfirmation() = runComposeUiTest {
        setContent {
            PikestaTheme { Surface { HomeContent(uiState = homeWithHeating(true)) } }
        }
        onNodeWithTag("heating_switch").performClick()
        onNode(isDialog()).captureRoboImage()
    }

    private fun homeWithHeating(active: Boolean, strategy: String? = "COMFORT") = HomeUiState.Success(
        data = HomeResponse(
            globalState = GlobalState(
                heatingActive = FieldResult.Success(active),
                strategy = FieldResult.Success(strategy)
            ),
            areas = listOf(anArea("Soggiorno", FieldResult.Success(19.5), FieldResult.Success(21.0)))
        )
    )

    // Each case of the target: below it (highlighted), none, not readable, measured temperature not readable,
    // above it (not highlighted).
    private val targetTemperatureUiState = HomeUiState.Success(
        data = HomeResponse(
            globalState = GlobalState(
                heatingActive = FieldResult.Success(true),
                strategy = FieldResult.Success("COMFORT")
            ),
            areas = listOf(
                anArea("Soggiorno", FieldResult.Success(19.53), FieldResult.Success(21.25)),
                anArea("Cantina", FieldResult.Success(14.0), FieldResult.Success(null)),
                anArea("Cucina", FieldResult.Success(19.5), FieldResult.Failure("error")),
                anArea("Camera", FieldResult.Failure("error"), FieldResult.Success(21.0)),
                anArea("Bagno", FieldResult.Success(21.5), FieldResult.Success(21.0))
            )
        )
    )

    private fun anArea(
        name: String,
        currentTemperature: FieldResult<Double?>,
        targetTemperature: FieldResult<Double?>,
        heaterOn: FieldResult<Boolean?> = FieldResult.Success(null),
    ) = Area(
        id = name,
        name = name,
        measurements = AreaMeasurements(
            heating = HeatingMeasurements(
                currentTemperature = currentTemperature,
                targetTemperature = targetTemperature,
                heaterOn = heaterOn
            ),
            humidity = HumidityMeasurements(relative = FieldResult.Success(0.45))
        )
    )
}
