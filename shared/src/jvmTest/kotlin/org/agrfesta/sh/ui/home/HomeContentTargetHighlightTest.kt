package org.agrfesta.sh.ui.home

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.v2.runComposeUiTest
import io.kotest.matchers.shouldBe
import org.agrfesta.sh.ui.api.FieldResult
import org.agrfesta.sh.ui.theme.heating
import kotlin.test.Test

/** The target of an area stands out only while the measured temperature is lower. */
@OptIn(ExperimentalTestApi::class)
class HomeContentTargetHighlightTest {

    @Test
    fun `should show the target in the heating colour when the measured temperature is lower`() = runComposeUiTest {
        // Given
        val uiState = aHomeWithOneHeatedArea(currentTemperature = FieldResult.Success(19.5), targetTemperature = 21.0)

        // When
        val colors = showHome(uiState)

        // Then
        onNodeWithContentDescription("Obiettivo 21.0°", useUnmergedTree = true).textColor() shouldBe colors.heating
    }

    @Test
    fun `should show the target in the secondary text colour when the measured temperature is equal`() =
        runComposeUiTest {
            // Given
            val uiState = aHomeWithOneHeatedArea(currentTemperature = FieldResult.Success(18.0), targetTemperature = 18.0)

            // When
            val colors = showHome(uiState)

            // Then
            onNodeWithContentDescription("Obiettivo 18.0°", useUnmergedTree = true).textColor() shouldBe
                colors.onSurfaceVariant
        }

    @Test
    fun `should show the target in the secondary text colour when the measured temperature is higher`() =
        runComposeUiTest {
            // Given
            val uiState = aHomeWithOneHeatedArea(currentTemperature = FieldResult.Success(20.5), targetTemperature = 20.0)

            // When
            val colors = showHome(uiState)

            // Then
            onNodeWithContentDescription("Obiettivo 20.0°", useUnmergedTree = true).textColor() shouldBe
                colors.onSurfaceVariant
        }

    @Test
    fun `should show the target in the secondary text colour when there is no measured temperature`() =
        runComposeUiTest {
            // Given
            val uiState = aHomeWithOneHeatedArea(currentTemperature = FieldResult.Success(null), targetTemperature = 21.0)

            // When
            val colors = showHome(uiState)

            // Then
            onNodeWithContentDescription("Obiettivo 21.0°", useUnmergedTree = true).textColor() shouldBe
                colors.onSurfaceVariant
        }

    @Test
    fun `should show the target in the secondary text colour when the measured temperature is not readable`() =
        runComposeUiTest {
            // Given
            val uiState = aHomeWithOneHeatedArea(currentTemperature = FieldResult.Failure("error"), targetTemperature = 21.0)

            // When
            val colors = showHome(uiState)

            // Then
            onNodeWithContentDescription("Obiettivo 21.0°", useUnmergedTree = true).textColor() shouldBe
                colors.onSurfaceVariant
        }
}

/** Shows the dashboard and returns the colours of the theme it is drawn with. */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.showHome(uiState: HomeUiState): ColorScheme {
    lateinit var colors: ColorScheme
    setContent {
        colors = MaterialTheme.colorScheme
        HomeContent(uiState = uiState)
    }
    waitForIdle()
    return colors
}

private fun aHomeWithOneHeatedArea(currentTemperature: FieldResult<Double?>, targetTemperature: Double) =
    HomeUiState.Success(
        data = aHomeResponse().copy(
            globalState = aGlobalState(heatingActive = FieldResult.Success(true)),
            areas = listOf(
                anArea(
                    measurements = anAreaMeasurements(
                        heating = aHeatingMeasurements(
                            currentTemperature = currentTemperature,
                            targetTemperature = FieldResult.Success(targetTemperature)
                        )
                    )
                )
            )
        )
    )
