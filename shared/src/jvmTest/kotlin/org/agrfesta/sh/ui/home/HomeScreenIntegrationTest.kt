package org.agrfesta.sh.ui.home

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.agrfesta.sh.ui.api.FieldResult
import org.agrfesta.sh.ui.api.HeatingApiClient
import org.agrfesta.sh.ui.api.HeatingStrategy
import org.agrfesta.sh.ui.api.HomeStreamApiClient
import org.agrfesta.sh.ui.api.HomeStreamEvent
import org.agrfesta.sh.ui.api.SetHeatingEnabledResult
import org.agrfesta.sh.ui.api.SetHeatingStrategyResult
import org.agrfesta.sh.ui.platform.TokenRepository
import org.agrfesta.sh.ui.theme.heating
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class HomeScreenIntegrationTest {

    private val homeStreamApiClient = mockk<HomeStreamApiClient>()
    private val heatingApiClient = mockk<HeatingApiClient>()
    private val viewModel = HomeViewModel(
        homeStreamApiClient,
        heatingApiClient,
        mockk<TokenRepository>().also { every { it.getToken() } returns "test-token" },
        TestScope(UnconfinedTestDispatcher())
    )

    @Test
    fun `should show the target temperature when the stream reports that heating became active`() = runComposeUiTest {
        // Given
        val heatingOff = aHomeResponse().copy(
            globalState = aGlobalState(heatingActive = FieldResult.Success(false)),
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
        val stream = MutableStateFlow<HomeStreamEvent>(HomeStreamEvent.Data(heatingOff))
        every { homeStreamApiClient.streamHome("test-token") } returns stream
        setContent { HomeScreen(viewModel = viewModel) }
        onNodeWithText("19.5°").assertIsDisplayed()
        onNodeWithText("21.0°").assertDoesNotExist()

        // When
        stream.value = HomeStreamEvent.Data(
            heatingOff.copy(globalState = aGlobalState(heatingActive = FieldResult.Success(true)))
        )

        // Then
        onNodeWithText("19.5°").assertIsDisplayed()
        onNodeWithText("21.0°").assertIsDisplayed()
    }

    @Test
    fun `should stop highlighting the target when the stream reports that the area reached it`() = runComposeUiTest {
        // Given
        val belowTarget = aHomeResponse().copy(
            globalState = aGlobalState(heatingActive = FieldResult.Success(true)),
            areas = listOf(
                anArea(
                    name = "Soggiorno",
                    measurements = anAreaMeasurements(
                        heating = aHeatingMeasurements(
                            currentTemperature = FieldResult.Success(20.5),
                            targetTemperature = FieldResult.Success(21.0)
                        )
                    )
                )
            )
        )
        val stream = MutableStateFlow<HomeStreamEvent>(HomeStreamEvent.Data(belowTarget))
        every { homeStreamApiClient.streamHome("test-token") } returns stream
        lateinit var colors: ColorScheme
        setContent {
            colors = MaterialTheme.colorScheme
            HomeScreen(viewModel = viewModel)
        }
        onNodeWithContentDescription("Obiettivo 21.0°", useUnmergedTree = true).textColor() shouldBe colors.heating

        // When
        stream.value = HomeStreamEvent.Data(
            belowTarget.copy(
                areas = belowTarget.areas.map { area ->
                    area.copy(
                        measurements = area.measurements.copy(
                            heating = aHeatingMeasurements(
                                currentTemperature = FieldResult.Success(21.0),
                                targetTemperature = FieldResult.Success(21.0)
                            )
                        )
                    )
                }
            )
        )

        // Then
        onNodeWithContentDescription("Temperatura 21.0°", useUnmergedTree = true).assertIsDisplayed()
        onNodeWithContentDescription("Obiettivo 21.0°", useUnmergedTree = true).textColor() shouldBe
            colors.onSurfaceVariant
    }

    @Test
    fun `should remove the signal of the heating when the stream reports that the heater went off`() = runComposeUiTest {
        // Given
        val heaterOn = aHomeWithHeater(on = true)
        val stream = MutableStateFlow<HomeStreamEvent>(HomeStreamEvent.Data(heaterOn))
        every { homeStreamApiClient.streamHome("test-token") } returns stream
        setContent { HomeScreen(viewModel = viewModel) }
        onNodeWithContentDescription("Riscaldamento acceso", useUnmergedTree = true).assertIsDisplayed()

        // When
        stream.value = HomeStreamEvent.Data(aHomeWithHeater(on = false))

        // Then
        onNodeWithText("Soggiorno").assertIsDisplayed()
        onNodeWithContentDescription("Riscaldamento acceso", useUnmergedTree = true).assertDoesNotExist()
    }

    private fun aHomeWithHeater(on: Boolean) = aHomeResponse().copy(
        areas = listOf(
            anArea(
                name = "Soggiorno",
                measurements = anAreaMeasurements(
                    heating = aHeatingMeasurements(heaterOn = FieldResult.Success(on))
                )
            )
        )
    )

    @Test
    fun `should switch heating on when the user confirms and the backend accepts`() = runComposeUiTest {
        // Given
        streamShowsHeating(active = false)
        coEvery { heatingApiClient.setEnabled("test-token", true) } returns
            SetHeatingEnabledResult.Success(enabled = true, failedHeaters = emptyList())
        setContent { HomeScreen(viewModel = viewModel) }

        // When
        onNodeWithTag("heating_switch").performClick()
        onNodeWithText("Accendi").performClick()

        // Then
        onNodeWithTag("heating_switch").assertIsOn()
    }

    @Test
    fun `should show the failed switch-on until the user closes it`() = runComposeUiTest {
        // Given
        streamShowsHeating(active = false)
        coEvery { heatingApiClient.setEnabled("test-token", true) } throws RuntimeException("Network error")
        setContent { HomeScreen(viewModel = viewModel) }
        onNodeWithTag("heating_switch").performClick()
        onNodeWithText("Accendi").performClick()
        onNodeWithText("Accensione non riuscita").assertIsDisplayed()

        // When
        onNodeWithContentDescription("Chiudi errore di accensione").performClick()

        // Then
        onNodeWithText("Accensione non riuscita").assertDoesNotExist()
    }

    @Test
    fun `should clear the switch-off warning when the retry reaches every heater`() = runComposeUiTest {
        // Given
        streamShowsHeating(active = true)
        val firstResponse = CompletableDeferred<SetHeatingEnabledResult>()
        val retryResponse = CompletableDeferred<SetHeatingEnabledResult>()
        coEvery { heatingApiClient.setEnabled("test-token", false) } coAnswers {
            firstResponse.await()
        } coAndThen {
            retryResponse.await()
        }
        setContent { HomeScreen(viewModel = viewModel) }

        // When
        onNodeWithTag("heating_switch").performClick()
        onNodeWithText("Spegni").performClick()

        // Then
        onNodeWithText("Spegnimento in corso…").assertIsDisplayed()

        // When
        firstResponse.complete(
            SetHeatingEnabledResult.Success(
                enabled = false,
                failedHeaters = listOf("3f1c9a52-6a1e-4c0b-9d7e-2b8f4e1a7c60")
            )
        )

        // Then
        onNodeWithTag("heating_switch").assertIsOff()
        onNodeWithText("1 termosifone potrebbe essere ancora acceso").assertIsDisplayed()

        // When
        onNodeWithText("Riprova").performClick()
        onNodeWithText("Spegnimento in corso…").assertIsDisplayed()
        retryResponse.complete(SetHeatingEnabledResult.Success(enabled = false, failedHeaters = emptyList()))

        // Then
        onNodeWithText("1 termosifone potrebbe essere ancora acceso").assertDoesNotExist()
        onNodeWithText("Spegnimento in corso…").assertDoesNotExist()
    }

    @Test
    fun `should show the switch-off warning until the user closes it`() = runComposeUiTest {
        // Given
        streamShowsHeating(active = true)
        coEvery { heatingApiClient.setEnabled("test-token", false) } throws RuntimeException("Network error")
        setContent { HomeScreen(viewModel = viewModel) }
        onNodeWithTag("heating_switch").performClick()
        onNodeWithText("Spegni").performClick()
        onNodeWithText("Riprova").assertIsDisplayed()

        // When
        onNodeWithContentDescription("Chiudi avviso di spegnimento").performClick()

        // Then
        onNodeWithText("Riprova").assertDoesNotExist()
    }

    @Test
    fun `should show the chosen strategy when the backend confirms it`() = runComposeUiTest {
        // Given
        streamShowsHeating(active = true, strategy = "COMFORT")
        val response = CompletableDeferred<SetHeatingStrategyResult>()
        coEvery { heatingApiClient.setStrategy("test-token", HeatingStrategy.ECONOMY) } coAnswers { response.await() }
        setContent { HomeScreen(viewModel = viewModel) }

        // When
        onNodeWithText("Risparmio").performClick()

        // Then
        onNodeWithText("Comfort").assertIsSelected()
        onNodeWithText("Cambio in corso…").assertIsDisplayed()

        // When
        response.complete(SetHeatingStrategyResult.Success(HeatingStrategy.ECONOMY))

        // Then
        onNodeWithText("Risparmio").assertIsSelected()
        onNodeWithText("Scalda quando ne hanno bisogno più aree").assertIsDisplayed()
        onNodeWithText("Cambio in corso…").assertDoesNotExist()
    }

    @Test
    fun `should show the failed strategy change until the user closes it`() = runComposeUiTest {
        // Given
        streamShowsHeating(active = true, strategy = "COMFORT")
        coEvery { heatingApiClient.setStrategy("test-token", HeatingStrategy.ECONOMY) } throws
            RuntimeException("Network error")
        setContent { HomeScreen(viewModel = viewModel) }
        onNodeWithText("Risparmio").performClick()
        onNodeWithText("Strategia non modificata").assertIsDisplayed()
        onNodeWithText("Comfort").assertIsSelected()

        // When
        onNodeWithContentDescription("Chiudi errore di strategia").performClick()

        // Then
        onNodeWithText("Strategia non modificata").assertDoesNotExist()
    }

    private fun streamShowsHeating(active: Boolean, strategy: String? = null) {
        val home = aHomeResponse().copy(
            globalState = aGlobalState(
                heatingActive = FieldResult.Success(active),
                strategy = FieldResult.Success(strategy)
            )
        )
        every { homeStreamApiClient.streamHome("test-token") } returns MutableStateFlow(HomeStreamEvent.Data(home))
    }
}
