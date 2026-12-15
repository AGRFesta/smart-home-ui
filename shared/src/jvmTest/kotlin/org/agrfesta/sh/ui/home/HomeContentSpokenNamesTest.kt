package org.agrfesta.sh.ui.home

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteractionCollection
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.v2.runComposeUiTest
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import kotlin.test.Test
import org.agrfesta.sh.ui.api.FieldResult

/** What a screen reader says for the signs of the dashboard that are not words. */
@OptIn(ExperimentalTestApi::class)
class HomeContentSpokenNamesTest {

    @Test
    fun `should read the alert signal of a card with the number of alerts, and have none without alerts`() =
        runComposeUiTest {
            // Given
            val uiState = HomeUiState.Success(
                data = aHomeResponse().copy(
                    areas = listOf(
                        anArea(id = "kitchen", activeAlerts = FieldResult.Success(emptyList())),
                        anArea(id = "living-room", activeAlerts = FieldResult.Success(listOf("BATTERY_LOW"))),
                        anArea(id = "bedroom", activeAlerts = FieldResult.Success(listOf("BATTERY_LOW", "UNREACHABLE")))
                    )
                )
            )

            // When
            setContent { HomeContent(uiState = uiState) }

            // Then
            onAllNodes(hasContentDescription("allert", substring = true), useUnmergedTree = true).readings() shouldBe
                listOf("1 allerta", "2 allerte")
        }

    @Test
    fun `should name the missing value in place of each unreadable value of the strategy and of an area`() =
        runComposeUiTest {
            // Given
            val uiState = HomeUiState.Success(
                data = aHomeResponse().copy(
                    globalState = aGlobalState(
                        heatingActive = FieldResult.Success(true),
                        strategy = FieldResult.Failure("error")
                    ),
                    areas = listOf(
                        anArea(
                            activeAlerts = FieldResult.Failure("error"),
                            measurements = anAreaMeasurements(
                                humidity = aHumidityMeasurements(relative = FieldResult.Failure("error")),
                                heating = aHeatingMeasurements(
                                    currentTemperature = FieldResult.Failure("error"),
                                    targetTemperature = FieldResult.Failure("error")
                                )
                            )
                        )
                    )
                )
            )

            // When
            setContent { HomeContent(uiState = uiState) }

            // Then
            onAllNodes(hasContentDescription("non disponibil", substring = true), useUnmergedTree = true)
                .readings() shouldContainExactlyInAnyOrder listOf(
                    "Strategia non disponibile",
                    "Allerte non disponibili",
                    "Umidità non disponibile",
                    "Temperatura non disponibile",
                    "Obiettivo non disponibile"
                )
        }

    @Test
    fun `should read each measurement of a card with its name`() = runComposeUiTest {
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
        onAllNodes(hasAnyContentDescription(), useUnmergedTree = true).readings() shouldContainAll
            listOf("Umidità 45%", "Temperatura 19.5°", "Obiettivo 21.0°")
    }

    @Test
    fun `should show the arrow before the target without reading it`() = runComposeUiTest {
        // Given
        val uiState = HomeUiState.Success(
            data = aHomeResponse().copy(
                globalState = aGlobalState(heatingActive = FieldResult.Success(true)),
                areas = listOf(
                    anArea(
                        measurements = anAreaMeasurements(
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
        onAllNodes(hasText("→", substring = true), useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun `should show a dash for an absent measurement and read it with its name`() = runComposeUiTest {
        // Given
        val uiState = HomeUiState.Success(
            data = aHomeResponse().copy(
                areas = listOf(
                    anArea(
                        name = "Soggiorno",
                        measurements = anAreaMeasurements(
                            humidity = aHumidityMeasurements(relative = FieldResult.Success(null)),
                            heating = aHeatingMeasurements(currentTemperature = FieldResult.Success(null))
                        )
                    )
                )
            )
        )

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onAllNodes(hasText("─"), useUnmergedTree = true).readings() shouldBe
            listOf("Umidità assente", "Temperatura assente")
    }

    @Test
    fun `should name the heating state in place of it when it is not readable`() = runComposeUiTest {
        // Given
        val uiState = HomeUiState.Success(
            data = aHomeResponse().copy(globalState = aGlobalState(heatingActive = FieldResult.Failure("error")))
        )

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onAllNodes(hasContentDescription("non disponibil", substring = true), useUnmergedTree = true).readings() shouldBe
            listOf("Stato del riscaldamento non disponibile")
    }
}

/** The content descriptions of each node, as a screen reader says them. */
private fun SemanticsNodeInteractionCollection.readings() =
    fetchSemanticsNodes().map { node ->
        node.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }.joinToString(separator = " ")
    }

private fun hasAnyContentDescription() = SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription)
