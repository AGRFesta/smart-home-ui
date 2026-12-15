package org.agrfesta.sh.ui.home

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import org.agrfesta.sh.ui.api.FieldResult
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class HomeContentTargetTemperatureTest {

    @Test
    fun `should show only the measured temperature when the area has no target`() = runComposeUiTest {
        // Given
        val uiState = aHomeWithOneArea(
            heatingActive = FieldResult.Success(true),
            currentTemperature = FieldResult.Success(14.0),
            targetTemperature = FieldResult.Success(null)
        )

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithText("14.0°", useUnmergedTree = true).assertIsDisplayed()
        onAllNodesWithText("°", substring = true, useUnmergedTree = true).assertCountEquals(1)
        onNodeWithTag("target_arrow", useUnmergedTree = true).assertDoesNotExist()
        onNodeWithText("─", useUnmergedTree = true).assertDoesNotExist()
        onNodeWithTag("target_temperature_warning", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `should show the measured temperature then the target when heating is active`() = runComposeUiTest {
        // Given
        val uiState = aHomeWithOneArea(
            heatingActive = FieldResult.Success(true),
            currentTemperature = FieldResult.Success(19.5),
            targetTemperature = FieldResult.Success(21.0)
        )

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        val measured = onNodeWithText("19.5°", useUnmergedTree = true).assertIsDisplayed().getBoundsInRoot()
        val arrow = onNodeWithTag("target_arrow", useUnmergedTree = true).assertIsDisplayed().getBoundsInRoot()
        val target = onNodeWithText("21.0°", useUnmergedTree = true).assertIsDisplayed().getBoundsInRoot()
        withClue("Expected measured temperature, arrow and target from left to right") {
            (measured.right <= arrow.left && arrow.right <= target.left) shouldBe true
        }
    }

    @Test
    fun `should show only the measured temperature when heating is inactive`() = runComposeUiTest {
        // Given
        val uiState = aHomeWithOneArea(
            heatingActive = FieldResult.Success(false),
            currentTemperature = FieldResult.Success(19.5),
            targetTemperature = FieldResult.Success(21.0)
        )

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithText("19.5°", useUnmergedTree = true).assertIsDisplayed()
        onNodeWithTag("target_arrow", useUnmergedTree = true).assertDoesNotExist()
        onNodeWithText("21.0°", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `should show only the measured temperature when the heating state is not readable`() = runComposeUiTest {
        // Given
        val uiState = aHomeWithOneArea(
            heatingActive = FieldResult.Failure("error"),
            currentTemperature = FieldResult.Success(19.5),
            targetTemperature = FieldResult.Success(21.0)
        )

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithText("19.5°", useUnmergedTree = true).assertIsDisplayed()
        onNodeWithTag("target_arrow", useUnmergedTree = true).assertDoesNotExist()
        onNodeWithText("21.0°", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `should show a warning in place of the target when the target is not readable`() = runComposeUiTest {
        // Given
        val uiState = aHomeWithOneArea(
            heatingActive = FieldResult.Success(true),
            currentTemperature = FieldResult.Success(19.5),
            targetTemperature = FieldResult.Failure("error")
        )

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithText("19.5°", useUnmergedTree = true).assertIsDisplayed()
        onNodeWithTag("target_arrow", useUnmergedTree = true).assertIsDisplayed()
        onNodeWithTag("target_temperature_warning", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `should show no warning for an unreadable target when heating is inactive`() = runComposeUiTest {
        // Given
        val uiState = aHomeWithOneArea(
            heatingActive = FieldResult.Success(false),
            currentTemperature = FieldResult.Success(19.5),
            targetTemperature = FieldResult.Failure("error")
        )

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithText("19.5°", useUnmergedTree = true).assertIsDisplayed()
        onNodeWithTag("target_arrow", useUnmergedTree = true).assertDoesNotExist()
        onNodeWithTag("target_temperature_warning", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `should still show the target when the measured temperature is not readable`() = runComposeUiTest {
        // Given
        val uiState = aHomeWithOneArea(
            heatingActive = FieldResult.Success(true),
            currentTemperature = FieldResult.Failure("error"),
            targetTemperature = FieldResult.Success(21.0)
        )

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithTag("temperature_warning", useUnmergedTree = true).assertIsDisplayed()
        onNodeWithTag("target_arrow", useUnmergedTree = true).assertIsDisplayed()
        onNodeWithText("21.0°", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `should still show the target when there is no measured temperature`() = runComposeUiTest {
        // Given
        val uiState = aHomeWithOneArea(
            heatingActive = FieldResult.Success(true),
            currentTemperature = FieldResult.Success(null),
            targetTemperature = FieldResult.Success(21.0)
        )

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithText("─", useUnmergedTree = true).assertIsDisplayed()
        onNodeWithTag("target_arrow", useUnmergedTree = true).assertIsDisplayed()
        onNodeWithText("21.0°", useUnmergedTree = true).assertIsDisplayed()
    }
}

private fun aHomeWithOneArea(
    heatingActive: FieldResult<Boolean>,
    currentTemperature: FieldResult<Double?>,
    targetTemperature: FieldResult<Double?>,
) = HomeUiState.Success(
    data = aHomeResponse().copy(
        globalState = aGlobalState(heatingActive = heatingActive),
        areas = listOf(
            anArea(
                measurements = anAreaMeasurements(
                    heating = aHeatingMeasurements(
                        currentTemperature = currentTemperature,
                        targetTemperature = targetTemperature
                    )
                )
            )
        )
    )
)
