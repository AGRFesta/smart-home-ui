package org.agrfesta.sh.ui.home

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.kotest.matchers.shouldBe
import org.agrfesta.sh.ui.api.FieldResult
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class HomeContentHeatingSwitchTest {

    @Test
    fun `should show the heating switch on when heating is active`() = runComposeUiTest {
        // Given
        val uiState = homeWithHeating(FieldResult.Success(true))

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithText("Riscaldamento").assertIsDisplayed()
        onNodeWithTag("heating_switch").assertIsDisplayed().assertIsOn()
        onNodeWithText("ATTIVO").assertDoesNotExist()
    }

    @Test
    fun `should show the heating switch off when heating is inactive`() = runComposeUiTest {
        // Given
        val uiState = homeWithHeating(FieldResult.Success(false))

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithText("Riscaldamento").assertIsDisplayed()
        onNodeWithTag("heating_switch").assertIsDisplayed().assertIsOff()
        onNodeWithText("INATTIVO").assertDoesNotExist()
    }

    @Test
    fun `should show a warning and no heating switch when the heating state is not readable`() = runComposeUiTest {
        // Given
        val uiState = homeWithHeating(FieldResult.Failure("error"))

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithText("Riscaldamento").assertIsDisplayed()
        onNodeWithTag("heating_active_warning").assertIsDisplayed()
        onNodeWithTag("heating_switch").assertDoesNotExist()
    }

    @Test
    fun `should ask for confirmation before switching heating on`() = runComposeUiTest {
        // Given
        val requests = mutableListOf<Boolean>()
        val uiState = homeWithHeating(FieldResult.Success(false))
        setContent { HomeContent(uiState = uiState, onHeatingEnabledChange = { requests += it }) }

        // When
        onNodeWithTag("heating_switch").performClick()

        // Then
        onNodeWithText("Accendere il riscaldamento?").assertIsDisplayed()
        onNodeWithText("Ogni area seguirà il suo programma.").assertIsDisplayed()
        onNodeWithText("Annulla").assertIsDisplayed()
        onNodeWithText("Accendi").assertIsDisplayed()
        onNodeWithTag("heating_switch").assertIsOff()
        requests shouldBe emptyList()
    }

    @Test
    fun `should close the confirmation and send nothing when the user cancels`() = runComposeUiTest {
        // Given
        val requests = mutableListOf<Boolean>()
        val uiState = homeWithHeating(FieldResult.Success(false))
        setContent { HomeContent(uiState = uiState, onHeatingEnabledChange = { requests += it }) }
        onNodeWithTag("heating_switch").performClick()

        // When
        onNodeWithText("Annulla").performClick()

        // Then
        onNodeWithText("Accendere il riscaldamento?").assertDoesNotExist()
        onNodeWithTag("heating_switch").assertIsOff()
        requests shouldBe emptyList()
    }

    @Test
    fun `should request switching heating on when the user confirms`() = runComposeUiTest {
        // Given
        val requests = mutableListOf<Boolean>()
        val uiState = homeWithHeating(FieldResult.Success(false))
        setContent { HomeContent(uiState = uiState, onHeatingEnabledChange = { requests += it }) }
        onNodeWithTag("heating_switch").performClick()

        // When
        onNodeWithText("Accendi").performClick()

        // Then
        requests shouldBe listOf(true)
        onNodeWithText("Accendere il riscaldamento?").assertDoesNotExist()
    }

    @Test
    fun `should request switching heating off only after the user confirms`() = runComposeUiTest {
        // Given
        val requests = mutableListOf<Boolean>()
        val uiState = homeWithHeating(FieldResult.Success(true))
        setContent { HomeContent(uiState = uiState, onHeatingEnabledChange = { requests += it }) }

        // When
        onNodeWithTag("heating_switch").performClick()

        // Then
        onNodeWithText("Spegnere il riscaldamento?").assertIsDisplayed()
        onNodeWithText("Tutti i termosifoni verranno spenti.").assertIsDisplayed()
        requests shouldBe emptyList()

        // When
        onNodeWithText("Spegni").performClick()

        // Then
        requests shouldBe listOf(false)
        onNodeWithText("Spegnere il riscaldamento?").assertDoesNotExist()
    }

    @Test
    fun `should block the switch and show the wait while heating is being switched off`() = runComposeUiTest {
        // Given
        val uiState = homeWithHeating(FieldResult.Success(true)).copy(pendingHeatingEnabled = false)

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithTag("heating_switch").assertIsOn().assertIsNotEnabled()
        onNodeWithText("Spegnimento in corso…").assertIsDisplayed()
    }

    @Test
    fun `should block the switch and show the wait while heating is being switched on`() = runComposeUiTest {
        // Given
        val uiState = homeWithHeating(FieldResult.Success(false)).copy(pendingHeatingEnabled = true)

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithTag("heating_switch").assertIsOff().assertIsNotEnabled()
        onNodeWithText("Accensione in corso…").assertIsDisplayed()
    }

    @Test
    fun `should tell that switching heating on failed and leave the switch usable`() = runComposeUiTest {
        // Given
        val uiState = homeWithHeating(FieldResult.Success(false)).copy(switchOnFailed = true)

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithText("Accensione non riuscita").assertIsDisplayed()
        onNodeWithTag("heating_switch").assertIsOff().assertIsEnabled()
    }

    @Test
    fun `should request closing the failed switch-on message`() = runComposeUiTest {
        // Given
        var dismissals = 0
        val uiState = homeWithHeating(FieldResult.Success(false)).copy(switchOnFailed = true)
        setContent { HomeContent(uiState = uiState, onSwitchOnFailureDismiss = { dismissals++ }) }

        // When
        onNodeWithContentDescription("Chiudi errore di accensione").performClick()

        // Then
        dismissals shouldBe 1
    }

    @Test
    fun `should warn that one heater may still be on and offer to retry`() = runComposeUiTest {
        // Given
        val uiState = homeWithHeating(FieldResult.Success(false))
            .copy(switchOffWarning = SwitchOffWarning.HeatersNotConfirmed(count = 1))

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithText("1 termosifone potrebbe essere ancora acceso").assertIsDisplayed()
        onNodeWithText("Riprova").assertIsDisplayed()
        onNodeWithContentDescription("Chiudi avviso di spegnimento").assertIsDisplayed()
    }

    @Test
    fun `should warn that more heaters may still be on`() = runComposeUiTest {
        // Given
        val uiState = homeWithHeating(FieldResult.Success(false))
            .copy(switchOffWarning = SwitchOffWarning.HeatersNotConfirmed(count = 2))

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithText("2 termosifoni potrebbero essere ancora accesi").assertIsDisplayed()
    }

    @Test
    fun `should warn that the switch-off is not confirmed and offer to retry`() = runComposeUiTest {
        // Given
        val uiState = homeWithHeating(FieldResult.Success(false))
            .copy(switchOffWarning = SwitchOffWarning.CommandNotConfirmed)

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithText("Spegnimento non confermato: i termosifoni potrebbero essere ancora accesi").assertIsDisplayed()
        onNodeWithText("Riprova").assertIsDisplayed()
    }

    @Test
    fun `should request switching heating off again without confirmation when the user retries`() = runComposeUiTest {
        // Given
        val requests = mutableListOf<Boolean>()
        val uiState = homeWithHeating(FieldResult.Success(false))
            .copy(switchOffWarning = SwitchOffWarning.HeatersNotConfirmed(count = 1))
        setContent { HomeContent(uiState = uiState, onHeatingEnabledChange = { requests += it }) }

        // When
        onNodeWithText("Riprova").performClick()

        // Then
        requests shouldBe listOf(false)
        onNodeWithText("Spegnere il riscaldamento?").assertDoesNotExist()
    }

    @Test
    fun `should keep the warning and block the retry while a command is in progress`() = runComposeUiTest {
        // Given
        val uiState = homeWithHeating(FieldResult.Success(false)).copy(
            pendingHeatingEnabled = false,
            switchOffWarning = SwitchOffWarning.HeatersNotConfirmed(count = 1)
        )

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithText("1 termosifone potrebbe essere ancora acceso").assertIsDisplayed()
        onNodeWithText("Riprova").assertIsNotEnabled()
    }

    @Test
    fun `should request closing the switch-off warning`() = runComposeUiTest {
        // Given
        var dismissals = 0
        val uiState = homeWithHeating(FieldResult.Success(false))
            .copy(switchOffWarning = SwitchOffWarning.HeatersNotConfirmed(count = 1))
        setContent { HomeContent(uiState = uiState, onSwitchOffWarningDismiss = { dismissals++ }) }

        // When
        onNodeWithContentDescription("Chiudi avviso di spegnimento").performClick()

        // Then
        dismissals shouldBe 1
    }

    @Test
    fun `should describe each close button when both messages are shown`() = runComposeUiTest {
        // Given
        val closed = mutableListOf<String>()
        val uiState = homeWithHeating(FieldResult.Success(false)).copy(
            switchOnFailed = true,
            switchOffWarning = SwitchOffWarning.HeatersNotConfirmed(count = 1)
        )
        setContent {
            HomeContent(
                uiState = uiState,
                onSwitchOnFailureDismiss = { closed += "failure" },
                onSwitchOffWarningDismiss = { closed += "warning" }
            )
        }

        // When
        onNodeWithContentDescription("Chiudi errore di accensione").performClick()
        onNodeWithContentDescription("Chiudi avviso di spegnimento").performClick()

        // Then
        closed shouldBe listOf("failure", "warning")
    }

    @Test
    fun `should describe what the heating switch controls`() = runComposeUiTest {
        // Given
        val uiState = homeWithHeating(FieldResult.Success(true))

        // When
        setContent { HomeContent(uiState = uiState) }

        // Then
        onNodeWithContentDescription("Riscaldamento").assertIsDisplayed().assertIsOn()
    }
}

private fun homeWithHeating(heatingActive: FieldResult<Boolean>) = HomeUiState.Success(
    data = aHomeResponse().copy(globalState = aGlobalState(heatingActive = heatingActive))
)
