package org.agrfesta.sh.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import kotlin.test.Test
import org.agrfesta.sh.ui.APP_VERSION
import org.agrfesta.sh.ui.api.FieldResult

@OptIn(ExperimentalTestApi::class)
class HomeContentTest {

    @Test
    fun `should show warning for heatingActive when FieldResult is Failure`() = runComposeUiTest {
        // Given
        val uiState = HomeUiState.Success(
            data = aHomeResponse().copy(
                globalState = aGlobalState(heatingActive = FieldResult.Failure("error"))
            )
        )

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithTag("heating_active_warning").assertIsDisplayed()
    }

    @Test
    fun `should hide humidity section when humidity measurements are null`() = runComposeUiTest {
        // Given
        val uiState = HomeUiState.Success(
            data = aHomeResponse().copy(
                areas = listOf(
                    anArea(measurements = anAreaMeasurements(humidity = null))
                )
            )
        )

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithTag("humidity_warning", useUnmergedTree = true).assertDoesNotExist()
        onNodeWithText("─").assertDoesNotExist()
    }

    @Test
    fun `should hide heating section when heating measurements are null`() = runComposeUiTest {
        // Given
        val uiState = HomeUiState.Success(
            data = aHomeResponse().copy(
                areas = listOf(
                    anArea(measurements = anAreaMeasurements(heating = null))
                )
            )
        )

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithTag("temperature_warning", useUnmergedTree = true).assertDoesNotExist()
        onNodeWithText("─").assertDoesNotExist()
    }

    @Test
    fun `should display warning when relative humidity is Failure`() = runComposeUiTest {
        // Given
        val uiState = HomeUiState.Success(
            data = aHomeResponse().copy(
                areas = listOf(
                    anArea(measurements = anAreaMeasurements(
                        humidity = aHumidityMeasurements(
                            relative = FieldResult.Failure("error")
                        )
                    ))
                )
            )
        )

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithTag("humidity_warning", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `should display dash when relative humidity is Success with null value`() = runComposeUiTest {
        // Given
        val uiState = HomeUiState.Success(
            data = aHomeResponse().copy(
                areas = listOf(
                    anArea(measurements = anAreaMeasurements(
                        humidity = aHumidityMeasurements(
                            relative = FieldResult.Success(null)
                        )
                    ))
                )
            )
        )

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithText("─").assertIsDisplayed()
    }

    @Test
    fun `should display humidity value as integer percentage when relative is Success with a value`() = runComposeUiTest {
        // Given
        val uiState = HomeUiState.Success(
            data = aHomeResponse().copy(
                areas = listOf(
                    anArea(measurements = anAreaMeasurements(
                        humidity = aHumidityMeasurements(
                            relative = FieldResult.Success(0.6)
                        )
                    ))
                )
            )
        )

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithText("60%").assertIsDisplayed()
    }

    @Test
    fun `should display humidity value rounded to nearest integer`() = runComposeUiTest {
        // Given
        val uiState = HomeUiState.Success(
            data = aHomeResponse().copy(
                areas = listOf(
                    anArea(measurements = anAreaMeasurements(
                        humidity = aHumidityMeasurements(
                            relative = FieldResult.Success(0.05)
                        )
                    ))
                )
            )
        )

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithText("5%").assertIsDisplayed()
    }

    @Test
    fun `should display warning when currentTemperature is Failure`() = runComposeUiTest {
        // Given
        val uiState = HomeUiState.Success(
            data = aHomeResponse().copy(
                areas = listOf(
                    anArea(measurements = anAreaMeasurements(
                        heating = aHeatingMeasurements(
                            currentTemperature = FieldResult.Failure("error")
                        )
                    ))
                )
            )
        )

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithTag("temperature_warning", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `should display dash when currentTemperature is Success with null value`() = runComposeUiTest {
        // Given
        val uiState = HomeUiState.Success(
            data = aHomeResponse().copy(
                areas = listOf(
                    anArea(measurements = anAreaMeasurements(
                        heating = aHeatingMeasurements(
                            currentTemperature = FieldResult.Success(null)
                        )
                    ))
                )
            )
        )

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithText("─").assertIsDisplayed()
    }

    @Test
    fun `should display temperature value when currentTemperature is Success with a value`() = runComposeUiTest {
        // Given
        val uiState = HomeUiState.Success(
            data = aHomeResponse().copy(
                areas = listOf(
                    anArea(measurements = anAreaMeasurements(
                        heating = aHeatingMeasurements(
                            currentTemperature = FieldResult.Success(21.5)
                        )
                    ))
                )
            )
        )

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithText("21.5°").assertIsDisplayed()
    }

    @Test
    fun `should not show alert indicator when area has no active alerts`() = runComposeUiTest {
        // Given
        val uiState = HomeUiState.Success(
            data = aHomeResponse().copy(
                areas = listOf(anArea(activeAlerts = FieldResult.Success(emptyList())))
            )
        )

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithTag("area_alert_indicator", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `should keep alert indicator visible when area name is long`() = runComposeUiTest {
        // Given
        val uiState = HomeUiState.Success(
            data = aHomeResponse().copy(
                areas = listOf(
                    anArea(
                        name = "Nome area estremamente lungo che riempie tutta la larghezza della card",
                        activeAlerts = FieldResult.Success(listOf("BATTERY_LOW"))
                    )
                )
            )
        )

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithTag("area_alert_indicator", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `should show alerts warning and still render measurements when activeAlerts is Failure`() = runComposeUiTest {
        // Given
        val uiState = HomeUiState.Success(
            data = aHomeResponse().copy(
                areas = listOf(
                    anArea(
                        activeAlerts = FieldResult.Failure("error"),
                        measurements = anAreaMeasurements(
                            heating = aHeatingMeasurements(
                                currentTemperature = FieldResult.Success(21.5)
                            )
                        )
                    )
                )
            )
        )

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithTag("area_alerts_warning", useUnmergedTree = true).assertIsDisplayed()
        onNodeWithText("21.5°").assertIsDisplayed()
    }

    @Test
    fun `should display area name`() = runComposeUiTest {
        // Given
        val uiState = HomeUiState.Success(
            data = aHomeResponse().copy(areas = listOf(anArea(name = "Living Room")))
        )

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithText("Living Room").assertIsDisplayed()
    }

    @Test
    fun `should display app header when state is Loading`() = runComposeUiTest {
        // When
        setContent { HomeContent(uiState = HomeUiState.Loading) }

        // Then
        onNodeWithTag("app_header_logo").assertIsDisplayed()
    }

    @Test
    fun `should display app header when state is Success`() = runComposeUiTest {
        // Given
        val uiState = HomeUiState.Success(data = aHomeResponse())

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithTag("app_header_logo").assertIsDisplayed()
    }

    @Test
    fun `should display loading indicator when state is Loading`() = runComposeUiTest {
        // When
        setContent { HomeContent(uiState = HomeUiState.Loading) }

        // Then
        onNodeWithTag("home_loading_indicator").assertIsDisplayed()
    }

    @Test
    fun `should display version footer when state is Loading`() = runComposeUiTest {
        // When
        setContent { HomeContent(uiState = HomeUiState.Loading) }

        // Then
        onNodeWithTag("version_footer").assertIsDisplayed()
    }

    @Test
    fun `should display version footer when state is Success`() = runComposeUiTest {
        // Given
        val uiState = HomeUiState.Success(data = aHomeResponse())

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithTag("version_footer").assertIsDisplayed()
    }

    @Test
    fun `should display only the app version in the version footer`() = runComposeUiTest {
        // When
        setContent { HomeContent(uiState = HomeUiState.Loading) }

        // Then
        onNodeWithTag("version_footer").assertTextEquals("smart-home v$APP_VERSION")
    }

    @Test
    fun `should show reconnecting indicator when connectionState is Reconnecting`() = runComposeUiTest {
        // Given
        val uiState = HomeUiState.Success(
            data = aHomeResponse(),
            connectionState = ConnectionState.Reconnecting
        )

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithTag("reconnecting_indicator").assertIsDisplayed()
    }

    @Test
    fun `should not show reconnecting indicator when connectionState is Connected`() = runComposeUiTest {
        // Given
        val uiState = HomeUiState.Success(
            data = aHomeResponse(),
            connectionState = ConnectionState.Connected
        )

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithTag("reconnecting_indicator").assertDoesNotExist()
    }

    @Test
    fun `should display error message when state is Error`() = runComposeUiTest {
        // Given
        val errorMessage = "Network error"

        // When
        setContent { HomeContent(uiState = HomeUiState.Error(errorMessage)) }

        // Then
        onNodeWithText(errorMessage).assertIsDisplayed()
    }

    @Test
    fun `should ask to open the area when the user taps its row`() = runComposeUiTest {
        // Given
        val uiState = HomeUiState.Success(
            data = aHomeResponse().copy(
                areas = listOf(
                    anArea(id = "kitchen", name = "Cucina"),
                    anArea(id = "living-room", name = "Soggiorno")
                )
            )
        )
        val opened = mutableListOf<String>()
        setContent { HomeContent(uiState = uiState, onAreaClick = { opened += it }) }

        // When
        onNodeWithText("Soggiorno").performClick()

        // Then
        opened shouldBe listOf("living-room")
    }

    @Test
    fun `should show the areas in one centred column at most 600 dp wide on a wide screen`() = runComposeUiTest {
        // Given
        val screenWidth = 1000.dp
        val uiState = HomeUiState.Success(
            data = aHomeResponse().copy(
                areas = listOf(
                    anArea(id = "kitchen", name = "Cucina"),
                    anArea(id = "living-room", name = "Soggiorno")
                )
            )
        )

        // When
        setContent {
            Box(modifier = Modifier.size(width = screenWidth, height = 700.dp)) { HomeContent(uiState = uiState) }
        }

        // Then
        val kitchen = onNodeWithText("Cucina").assertIsDisplayed().getBoundsInRoot()
        val livingRoom = onNodeWithText("Soggiorno").assertIsDisplayed().getBoundsInRoot()
        withClue("Expected one area below the other") {
            (kitchen.bottom <= livingRoom.top) shouldBe true
        }
        withClue("Expected rows at most 600 dp wide") {
            (kitchen.width <= 600.dp) shouldBe true
        }
        withClue("Expected rows centred on the screen") {
            (kitchen.left + kitchen.right) / 2 shouldBe screenWidth / 2
        }
    }
}
