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
        onNodeWithText("─", useUnmergedTree = true).assertDoesNotExist()
        onNodeWithTag("target_temperature_warning", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `should show humidity, measured temperature and target side by side, with the humidity below the name`() =
        runComposeUiTest {
            // Given
            val uiState = HomeUiState.Success(
                data = aHomeResponse().copy(
                    globalState = aGlobalState(heatingActive = FieldResult.Success(true)),
                    areas = listOf(
                        anArea(
                            name = "Soggiorno",
                            measurements = anAreaMeasurements(
                                humidity = aHumidityMeasurements(relative = FieldResult.Success(0.45)),
                                heating = aHeatingMeasurements(
                                    currentTemperature = FieldResult.Success(19.5),
                                    targetTemperature = FieldResult.Success(21.0)
                                )
                            )
                        )
                    )
                )
            )

            // When
            setContent { HomeContent(uiState = uiState) }

            // Then
            val name = onNodeWithText("Soggiorno", useUnmergedTree = true).assertIsDisplayed().getBoundsInRoot()
            val humidity = onNodeWithText("45%", useUnmergedTree = true).assertIsDisplayed().getBoundsInRoot()
            val measured = onNodeWithText("19.5°", useUnmergedTree = true).assertIsDisplayed().getBoundsInRoot()
            val target = onNodeWithText("21.0°", useUnmergedTree = true).assertIsDisplayed().getBoundsInRoot()
            withClue("Expected the humidity below the name") {
                (name.bottom <= humidity.top) shouldBe true
            }
            withClue("Expected humidity, measured temperature and target from left to right") {
                (humidity.right <= measured.left && measured.right <= target.left) shouldBe true
            }
            withClue("Expected humidity, measured temperature and target on the same line") {
                (humidity.top < measured.bottom && measured.top < humidity.bottom) shouldBe true
                (target.top < measured.bottom && measured.top < target.bottom) shouldBe true
            }
        }

    @Test
    fun `should keep the measured temperatures aligned when an area has no target`() = runComposeUiTest {
        // Given
        val uiState = HomeUiState.Success(
            data = aHomeResponse().copy(
                globalState = aGlobalState(heatingActive = FieldResult.Success(true)),
                areas = listOf(
                    anArea(
                        id = "living-room",
                        measurements = anAreaMeasurements(
                            heating = aHeatingMeasurements(
                                currentTemperature = FieldResult.Success(19.5),
                                targetTemperature = FieldResult.Success(21.25)
                            )
                        )
                    ),
                    anArea(
                        id = "hall",
                        measurements = anAreaMeasurements(
                            heating = aHeatingMeasurements(
                                currentTemperature = FieldResult.Success(17.5),
                                targetTemperature = FieldResult.Success(null)
                            )
                        )
                    )
                )
            )
        )

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        val withTarget = onNodeWithText("19.5°", useUnmergedTree = true).assertIsDisplayed().getBoundsInRoot()
        val withoutTarget = onNodeWithText("17.5°", useUnmergedTree = true).assertIsDisplayed().getBoundsInRoot()
        withClue("Expected the two measured temperatures to end at the same point") {
            withoutTarget.right shouldBe withTarget.right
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
        onNodeWithText("21.0°", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `should draw the warning of an unreadable temperature as large as the one of an unreadable target`() =
        runComposeUiTest {
            // Given
            val uiState = aHomeWithOneArea(
                heatingActive = FieldResult.Success(true),
                currentTemperature = FieldResult.Failure("error"),
                targetTemperature = FieldResult.Failure("error")
            )

            // When
            setContent { HomeContent(uiState = uiState) }

            // Then
            val temperatureWarning = onNodeWithTag("temperature_warning", useUnmergedTree = true).getBoundsInRoot()
            val targetWarning = onNodeWithTag("target_temperature_warning", useUnmergedTree = true).getBoundsInRoot()
            withClue("Expected the temperature warning as tall as the target one") {
                (temperatureWarning.bottom - temperatureWarning.top) shouldBe (targetWarning.bottom - targetWarning.top)
            }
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
