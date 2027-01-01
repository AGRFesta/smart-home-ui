package org.agrfesta.sh.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.kotest.assertions.withClue
import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.shouldBe
import org.agrfesta.sh.ui.api.FieldResult
import kotlin.test.Test

/** Nothing of an area is cut on a narrow phone with the largest system font. */
@OptIn(ExperimentalTestApi::class)
class HomeContentNarrowScreenTest {

    @Test
    fun `should show every value of an area whole on a 320 dp screen with the font at 200 percent`() =
        runComposeUiTest {
            // Given
            val screenWidth = 320.dp
            val uiState = HomeUiState.Success(
                data = aHomeResponse().copy(
                    globalState = aGlobalState(heatingActive = FieldResult.Success(true)),
                    areas = listOf(
                        anArea(
                            name = "Camera degli ospiti",
                            activeAlerts = FieldResult.Success(listOf("BATTERY_LOW", "UNREACHABLE")),
                            measurements = anAreaMeasurements(
                                humidity = aHumidityMeasurements(relative = FieldResult.Success(0.45)),
                                heating = aHeatingMeasurements(
                                    currentTemperature = FieldResult.Success(19.75),
                                    targetTemperature = FieldResult.Success(21.25)
                                )
                            )
                        )
                    )
                )
            )

            // When
            setContent {
                val density = LocalDensity.current.density
                CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 2f)) {
                    Box(modifier = Modifier.size(width = screenWidth, height = 2000.dp)) {
                        HomeContent(uiState = uiState)
                    }
                }
            }

            // Then
            onNodeWithText("Camera degli ospiti", useUnmergedTree = true).assertWhole(screenWidth)
            onNodeWithTag("area_alert_indicator", useUnmergedTree = true).assertIsDisplayed().assertInside(screenWidth)
            onNode(hasText("2") and hasParent(hasTestTag("area_alert_indicator")), useUnmergedTree = true)
                .assertWholeOnOneLine(screenWidth)
            onNodeWithText("45%", useUnmergedTree = true).assertWholeOnOneLine(screenWidth)
            onNodeWithText("19.75°", useUnmergedTree = true).assertWholeOnOneLine(screenWidth)
            onNodeWithText("21.25°", useUnmergedTree = true).assertWholeOnOneLine(screenWidth)
        }

    @Test
    fun `should show the name, the flame and the alerts of a heated area whole on a 320 dp screen with the font at 200 percent`() =
        runComposeUiTest {
            // Given
            val screenWidth = 320.dp
            val longName = "Videosorveglianza"
            val uiState = HomeUiState.Success(
                data = aHomeResponse().copy(
                    globalState = aGlobalState(heatingActive = FieldResult.Success(true)),
                    areas = listOf(
                        anArea(
                            name = longName,
                            activeAlerts = FieldResult.Success(listOf("BATTERY_LOW", "UNREACHABLE")),
                            measurements = anAreaMeasurements(
                                heating = aHeatingMeasurements(
                                    currentTemperature = FieldResult.Success(19.75),
                                    targetTemperature = FieldResult.Success(21.25),
                                    heaterOn = FieldResult.Success(true)
                                )
                            )
                        )
                    )
                )
            )

            // When
            setContent {
                val density = LocalDensity.current.density
                CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 2f)) {
                    Box(modifier = Modifier.size(width = screenWidth, height = 2000.dp)) {
                        HomeContent(uiState = uiState)
                    }
                }
            }

            // Then
            onNodeWithText(longName, useUnmergedTree = true).assertWholeOnOneLine(screenWidth)
            onNodeWithContentDescription("Riscaldamento acceso", useUnmergedTree = true)
                .assertIsDisplayed().assertInside(screenWidth)
            onNodeWithTag("area_alert_indicator", useUnmergedTree = true).assertIsDisplayed().assertInside(screenWidth)
            onNode(hasText("2") and hasParent(hasTestTag("area_alert_indicator")), useUnmergedTree = true)
                .assertWholeOnOneLine(screenWidth)
            onNodeWithText("19.75°", useUnmergedTree = true).assertWholeOnOneLine(screenWidth)
            onNodeWithText("21.25°", useUnmergedTree = true).assertWholeOnOneLine(screenWidth)
        }

    @Test
    fun `should keep the heating title whole on one line on a 320 dp screen with the font at 200 percent`() =
        runComposeUiTest {
            // Given
            val screenWidth = 320.dp
            val uiState = HomeUiState.Success(
                data = aHomeResponse().copy(
                    globalState = aGlobalState(heatingActive = FieldResult.Success(true))
                )
            )

            // When
            setContent {
                val density = LocalDensity.current.density
                CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 2f)) {
                    Box(modifier = Modifier.size(width = screenWidth, height = 2000.dp)) {
                        HomeContent(uiState = uiState)
                    }
                }
            }

            // Then
            onNodeWithText("Riscaldamento", useUnmergedTree = true).assertWholeOnOneLine(screenWidth)
        }

    @Test
    fun `should give both strategies the same text size on a 300 dp screen with the font at 200 percent`() =
        runComposeUiTest {
            // Given
            val screenWidth = 300.dp
            val uiState = HomeUiState.Success(
                data = aHomeResponse().copy(
                    globalState = aGlobalState(
                        heatingActive = FieldResult.Success(true),
                        strategy = FieldResult.Success("COMFORT")
                    )
                )
            )

            // When
            setContent {
                val density = LocalDensity.current.density
                CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 2f)) {
                    Box(modifier = Modifier.size(width = screenWidth, height = 2000.dp)) {
                        HomeContent(uiState = uiState)
                    }
                }
            }

            // Then
            val economy = onNodeWithText("Risparmio", useUnmergedTree = true).drawnTextSize()
            val comfort = onNodeWithText("Comfort", useUnmergedTree = true).drawnTextSize()
            withClue("Risparmio at $economy, Comfort at $comfort") {
                economy shouldBe (comfort plusOrMinus 0.5f)
            }
        }
}

/** The text is on the screen and nothing of it is cut, though it may wrap. */
private fun SemanticsNodeInteraction.assertWhole(screenWidth: Dp): SemanticsNodeInteraction {
    assertIsDisplayed().assertInside(screenWidth)
    val layout = textLayout()
    // A tolerance of one pixel: the box of a text is rounded to whole pixels, its glyphs are not.
    val linesFit = (0 until layout.lineCount).all { layout.getLineRight(it) <= layout.size.width + 1 }
    val heightFits = layout.multiParagraph.height <= layout.size.height + 1
    withClue("Expected no part of \"${layout.layoutInput.text}\" cut") { (linesFit && heightFits) shouldBe true }
    return this
}

private fun SemanticsNodeInteraction.assertWholeOnOneLine(screenWidth: Dp) {
    assertWhole(screenWidth)
    withClue("Expected the text on one line") { textLayout().lineCount shouldBe 1 }
}

private fun SemanticsNodeInteraction.assertInside(screenWidth: Dp): SemanticsNodeInteraction {
    val bounds = getBoundsInRoot()
    withClue("Expected it inside the screen, but it spans ${bounds.left} to ${bounds.right}") {
        (bounds.left >= 0.dp && bounds.right <= screenWidth && bounds.right > bounds.left) shouldBe true
    }
    return this
}

/**
 * How large the text of this one-line node is drawn, as the distance of its baseline from the top: the
 * height of the line stays the same when the text shrinks to fit, while its baseline moves up.
 */
private fun SemanticsNodeInteraction.drawnTextSize(): Float = textLayout().firstBaseline
