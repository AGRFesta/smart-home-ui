package org.agrfesta.sh.ui.home

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.unit.dp
import io.kotest.assertions.withClue
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import io.kotest.matchers.comparables.shouldBeLessThanOrEqualTo
import io.kotest.matchers.shouldBe
import org.agrfesta.sh.ui.api.FieldResult
import org.agrfesta.sh.ui.api.HeatingStrategy
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class HomeContentHeatingStrategyTest {

    @Test
    fun `should show Comfort selected and its explanation when the strategy is COMFORT`() = runComposeUiTest {
        // Given
        val uiState = homeWithStrategy(FieldResult.Success("COMFORT"))

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithText("Comfort").assertIsDisplayed().assertIsSelected()
        onNodeWithText("Risparmio").assertIsDisplayed().assertIsNotSelected()
        onNodeWithText("Scalda appena un'area ne ha bisogno").assertIsDisplayed()
        onNodeWithText("COMFORT").assertDoesNotExist()
    }

    @Test
    fun `should show Risparmio selected and its explanation when the strategy is ECONOMY`() = runComposeUiTest {
        // Given
        val uiState = homeWithStrategy(FieldResult.Success("ECONOMY"))

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithText("Risparmio").assertIsDisplayed().assertIsSelected()
        onNodeWithText("Comfort").assertIsDisplayed().assertIsNotSelected()
        onNodeWithText("Scalda quando ne hanno bisogno più aree").assertIsDisplayed()
        onNodeWithText("ECONOMY").assertDoesNotExist()
    }

    @Test
    fun `should show the choice with nothing selected when no strategy is set`() = runComposeUiTest {
        // Given
        val uiState = homeWithStrategy(FieldResult.Success(null))

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithText("Risparmio").assertIsDisplayed().assertIsNotSelected()
        onNodeWithText("Comfort").assertIsDisplayed().assertIsNotSelected()
        onNodeWithText("Nessuna strategia scelta").assertIsDisplayed()
    }

    @Test
    fun `should give each strategy a touch area at least 48 dp tall`() = runComposeUiTest {
        // Given
        val uiState = homeWithStrategy(FieldResult.Success("COMFORT"))

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithText("Risparmio").assertHeightIsAtLeast(48.dp)
        onNodeWithText("Comfort").assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `should underline the chosen strategy right below its text`() = runComposeUiTest {
        // Given
        val uiState = homeWithStrategy(FieldResult.Success("COMFORT"))

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        val text = onNodeWithText("Comfort", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val underline = onNodeWithTag("strategy_underline", useUnmergedTree = true).getUnclippedBoundsInRoot()
        withClue("gap between the text and its underline") {
            (underline.top - text.bottom) shouldBeGreaterThanOrEqualTo 0.dp
            (underline.top - text.bottom) shouldBeLessThanOrEqualTo 4.dp
        }
        withClue("underline as wide as the text") {
            underline.left shouldBe text.left
            underline.right shouldBe text.right
        }
    }

    @Test
    fun `should present the strategies to a screen reader as one choice among radio buttons`() = runComposeUiTest {
        // Given
        val uiState = homeWithStrategy(FieldResult.Success("COMFORT"))

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        val radioButtonInGroup = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton) and
            hasParent(SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup))
        onNodeWithText("Risparmio").assert(radioButtonInGroup)
        onNodeWithText("Comfort").assert(radioButtonInGroup)
    }

    @Test
    fun `should show a warning and no choice when the strategy is not readable`() = runComposeUiTest {
        // Given
        val uiState = homeWithStrategy(FieldResult.Failure("error"))

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithTag("strategy_warning").assertIsDisplayed()
        onNodeWithText("Risparmio").assertDoesNotExist()
        onNodeWithText("Comfort").assertDoesNotExist()
    }

    @Test
    fun `should show no choice when heating is off`() = runComposeUiTest {
        // Given
        val uiState = homeWithStrategy(FieldResult.Success("COMFORT"), heatingActive = FieldResult.Success(false))

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithText("Risparmio").assertDoesNotExist()
        onNodeWithText("Comfort").assertDoesNotExist()
    }

    @Test
    fun `should show no choice when the heating state is not readable`() = runComposeUiTest {
        // Given
        val uiState = homeWithStrategy(FieldResult.Success("COMFORT"), heatingActive = FieldResult.Failure("error"))

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithText("Risparmio").assertDoesNotExist()
        onNodeWithText("Comfort").assertDoesNotExist()
    }

    @Test
    fun `should request the other strategy at once when the user taps it`() = runComposeUiTest {
        // Given
        val requests = mutableListOf<HeatingStrategy>()
        val uiState = homeWithStrategy(FieldResult.Success("COMFORT"))
        setContent { HomeContent(uiState = uiState, onStrategyChange = { requests += it }) }

        // When
        onNodeWithText("Risparmio").performClick()

        // Then
        requests shouldBe listOf(HeatingStrategy.ECONOMY)
    }

    @Test
    fun `should request the tapped strategy when none is selected`() = runComposeUiTest {
        // Given
        val requests = mutableListOf<HeatingStrategy>()
        val uiState = homeWithStrategy(FieldResult.Success(null))
        setContent { HomeContent(uiState = uiState, onStrategyChange = { requests += it }) }

        // When
        onNodeWithText("Risparmio").performClick()

        // Then
        requests shouldBe listOf(HeatingStrategy.ECONOMY)
    }

    @Test
    fun `should request nothing when the user taps the selected strategy`() = runComposeUiTest {
        // Given
        val requests = mutableListOf<HeatingStrategy>()
        val uiState = homeWithStrategy(FieldResult.Success("COMFORT"))
        setContent { HomeContent(uiState = uiState, onStrategyChange = { requests += it }) }

        // When
        onNodeWithText("Comfort").performClick()

        // Then
        requests shouldBe emptyList()
    }

    @Test
    fun `should block the choice and show the wait in place of the explanation during a change`() = runComposeUiTest {
        // Given
        val uiState = homeWithStrategy(FieldResult.Success("COMFORT")).copy(pendingStrategy = HeatingStrategy.ECONOMY)

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithText("Comfort").assertIsSelected().assertIsNotEnabled()
        onNodeWithText("Risparmio").assertIsNotSelected().assertIsNotEnabled()
        onNodeWithText("Cambio in corso…").assertIsDisplayed()
        onNodeWithText("Scalda appena un'area ne ha bisogno").assertDoesNotExist()
    }

    @Test
    fun `should tell that the strategy did not change and leave the choice usable`() = runComposeUiTest {
        // Given
        val uiState = homeWithStrategy(FieldResult.Success("COMFORT")).copy(failedStrategy = HeatingStrategy.ECONOMY)

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithText("Strategia non modificata").assertIsDisplayed()
        onNodeWithText("Comfort").assertIsSelected().assertIsEnabled()
        onNodeWithText("Risparmio").assertIsNotSelected().assertIsEnabled()
        onNodeWithText("Scalda appena un'area ne ha bisogno").assertIsDisplayed()
    }

    @Test
    fun `should request closing the strategy failure`() = runComposeUiTest {
        // Given
        var dismissals = 0
        val uiState = homeWithStrategy(FieldResult.Success("COMFORT")).copy(failedStrategy = HeatingStrategy.ECONOMY)
        setContent { HomeContent(uiState = uiState, onStrategyFailureDismiss = { dismissals++ }) }

        // When
        onNodeWithContentDescription("Chiudi errore di strategia").performClick()

        // Then
        dismissals shouldBe 1
    }

    @Test
    fun `should leave the heating switch usable during a strategy change`() = runComposeUiTest {
        // Given
        val uiState = homeWithStrategy(FieldResult.Success("COMFORT")).copy(pendingStrategy = HeatingStrategy.ECONOMY)

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithTag("heating_switch").assertIsEnabled()
    }

    @Test
    fun `should leave the strategy choice usable during a heating command`() = runComposeUiTest {
        // Given
        val uiState = homeWithStrategy(FieldResult.Success("COMFORT")).copy(pendingHeatingEnabled = false)

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithText("Risparmio").assertIsEnabled()
        onNodeWithText("Comfort").assertIsEnabled()
    }
}

private fun homeWithStrategy(
    strategy: FieldResult<String?>,
    heatingActive: FieldResult<Boolean> = FieldResult.Success(true),
) = HomeUiState.Success(
    data = aHomeResponse().copy(globalState = aGlobalState(heatingActive = heatingActive, strategy = strategy))
)
