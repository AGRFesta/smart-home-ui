package org.agrfesta.sh.ui.home

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import org.agrfesta.sh.ui.api.FieldResult
import org.agrfesta.sh.ui.api.HeatingMeasurements
import org.agrfesta.sh.ui.theme.heating
import kotlin.test.Test

/** The dashboard tells in which areas the heating is on right now. */
@OptIn(ExperimentalTestApi::class)
class HomeContentHeaterOnTest {

    @Test
    fun `should read that the heating is on only on the row of an area whose heater is on`() = runComposeUiTest {
        // Given
        val cases = listOf(
            FieldResult.Success(true) to 1,
            FieldResult.Success(false) to 0,
            FieldResult.Success(null) to 0
        )
        var uiState by mutableStateOf<HomeUiState>(aHomeWith(aHeatingMeasurements()))
        setContent { HomeContent(uiState = uiState) }

        cases.forEach { (heaterOn, expectedSignals) ->
            withClue(heaterOn) {
                // When
                uiState = aHomeWith(aHeatingMeasurements(heaterOn = heaterOn))
                waitForIdle()

                // Then
                onNodeWithText("Soggiorno").assertIsDisplayed()
                onAllNodes(hasContentDescription("Riscaldamento acceso"), useUnmergedTree = true)
                    .assertCountEquals(expectedSignals)
                onAllNodes(hasContentDescription("Stato del termostato non disponibile"), useUnmergedTree = true)
                    .assertCountEquals(0)
            }
        }
    }

    @Test
    fun `should name the heater state in place of the signal when it is not known`() = runComposeUiTest {
        // Given
        val uiState = aHomeWith(aHeatingMeasurements(heaterOn = FieldResult.Failure("unknown state")))

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithContentDescription("Stato del termostato non disponibile", useUnmergedTree = true).assertIsDisplayed()
        onNodeWithContentDescription("Riscaldamento acceso", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `should highlight the target without the signal when the area is below it and its heater is off`() =
        runComposeUiTest {
            // Given
            val uiState = aHomeWith(
                aHeatingMeasurements(
                    currentTemperature = FieldResult.Success(19.5),
                    targetTemperature = FieldResult.Success(20.0),
                    heaterOn = FieldResult.Success(false)
                )
            )

            // When
            lateinit var colors: ColorScheme
            setContent {
                colors = MaterialTheme.colorScheme
                HomeContent(uiState = uiState)
            }

            // Then
            onNodeWithContentDescription("Obiettivo 20.0°", useUnmergedTree = true).textColor() shouldBe colors.heating
            onNodeWithContentDescription("Riscaldamento acceso", useUnmergedTree = true).assertDoesNotExist()
        }

    @Test
    fun `should show the signal without highlighting the target when the area is above it and its heater is on`() =
        runComposeUiTest {
            // Given
            val uiState = aHomeWith(
                aHeatingMeasurements(
                    currentTemperature = FieldResult.Success(20.5),
                    targetTemperature = FieldResult.Success(20.0),
                    heaterOn = FieldResult.Success(true)
                )
            )

            // When
            lateinit var colors: ColorScheme
            setContent {
                colors = MaterialTheme.colorScheme
                HomeContent(uiState = uiState)
            }

            // Then
            onNodeWithContentDescription("Obiettivo 20.0°", useUnmergedTree = true).textColor() shouldBe
                colors.onSurfaceVariant
            onNodeWithContentDescription("Riscaldamento acceso", useUnmergedTree = true).assertIsDisplayed()
        }

    @Test
    fun `should show the signal and no target when a heater stayed on with heating off`() = runComposeUiTest {
        // Given
        val uiState = aHomeWith(
            aHeatingMeasurements(
                targetTemperature = FieldResult.Success(21.0),
                heaterOn = FieldResult.Success(true)
            ),
            heatingActive = false
        )

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithContentDescription("Riscaldamento acceso", useUnmergedTree = true).assertIsDisplayed()
        onNodeWithText("21.0°", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `should draw an unknown heater state differently from unavailable alerts`() = runComposeUiTest {
        // Given
        val uiState = aHomeWith(
            aHeatingMeasurements(heaterOn = FieldResult.Failure("unknown state")),
            activeAlerts = FieldResult.Failure("alerts unavailable")
        )

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        val heaterSign = onNodeWithContentDescription("Stato del termostato non disponibile", useUnmergedTree = true)
        val alertsSign = onNodeWithContentDescription("Allerte non disponibili", useUnmergedTree = true)
        withClue("the two signs have the same pixels") {
            (heaterSign.pixels() == alertsSign.pixels()) shouldBe false
        }
    }

    private fun SemanticsNodeInteraction.pixels(): List<Int> = captureToImage().toPixelMap().buffer.toList()

    private fun aHomeWith(
        heating: HeatingMeasurements,
        heatingActive: Boolean = true,
        activeAlerts: FieldResult<List<String>> = FieldResult.Success(emptyList()),
    ) = HomeUiState.Success(
        data = aHomeResponse().copy(
            globalState = aGlobalState(heatingActive = FieldResult.Success(heatingActive)),
            areas = listOf(
                anArea(
                    name = "Soggiorno",
                    measurements = anAreaMeasurements(heating = heating),
                    activeAlerts = activeAlerts
                )
            )
        )
    )
}
