package org.agrfesta.sh.ui.home

import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.setMain
import org.agrfesta.sh.ui.api.FieldResult
import org.agrfesta.sh.ui.api.HeatingApiClient
import org.agrfesta.sh.ui.api.HomeResponse
import org.agrfesta.sh.ui.api.HomeStreamApiClient
import org.agrfesta.sh.ui.api.HomeStreamEvent
import org.agrfesta.sh.ui.api.SetHeatingEnabledResult
import org.agrfesta.sh.ui.platform.TokenRepository
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelSetHeatingEnabledTest {

    private val testDispatcher = StandardTestDispatcher()
    private val testScope = TestScope(testDispatcher)
    private val streamEvents = Channel<HomeStreamEvent>(Channel.UNLIMITED)
    private val homeStreamApiClient = mockk<HomeStreamApiClient>()
    private val heatingApiClient = mockk<HeatingApiClient>()
    private val tokenRepository = mockk<TokenRepository>()
    private val viewModel = HomeViewModel(homeStreamApiClient, heatingApiClient, tokenRepository, testScope)

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { tokenRepository.getToken() } returns "test-token"
        every { homeStreamApiClient.streamHome("test-token") } returns streamEvents.receiveAsFlow()
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `should report heating on when the backend confirms the switch-on`() {
        // Given
        dashboardShows(homeWithHeating(false))
        coEvery { heatingApiClient.setEnabled("test-token", true) } returns confirmed(true)

        // When
        viewModel.setHeatingEnabled(true)
        testScope.runCurrent()

        // Then
        successState().data shouldBe homeWithHeating(true)
    }

    @Test
    fun `should report heating off when the backend confirms the switch-off`() {
        // Given
        dashboardShows(homeWithHeating(true))
        coEvery { heatingApiClient.setEnabled("test-token", false) } returns confirmed(false)

        // When
        viewModel.setHeatingEnabled(false)
        testScope.runCurrent()

        // Then
        successState().data shouldBe homeWithHeating(false)
    }

    @Test
    fun `should report heating on when the backend confirms while the stream is reconnecting`() {
        // Given
        dashboardShows(homeWithHeating(false))
        streamEvents.close()
        testScope.runCurrent()
        successState().connectionState shouldBe ConnectionState.Reconnecting
        coEvery { heatingApiClient.setEnabled("test-token", true) } returns confirmed(true)

        // When
        viewModel.setHeatingEnabled(true)
        testScope.runCurrent()

        // Then
        val state = successState()
        state.data shouldBe homeWithHeating(true)
        state.connectionState shouldBe ConnectionState.Reconnecting
    }

    @Test
    fun `should report the command as in progress until the backend responds`() {
        // Given
        dashboardShows(homeWithHeating(true))
        val response = CompletableDeferred<SetHeatingEnabledResult>()
        coEvery { heatingApiClient.setEnabled("test-token", false) } coAnswers { response.await() }

        // When
        viewModel.setHeatingEnabled(false)
        testScope.runCurrent()

        // Then
        successState() shouldBe HomeUiState.Success(homeWithHeating(true), pendingHeatingEnabled = false)

        // When
        response.complete(confirmed(false))
        testScope.runCurrent()

        // Then
        successState() shouldBe HomeUiState.Success(homeWithHeating(false), pendingHeatingEnabled = null)
    }

    @Test
    fun `should send a single request when a command arrives while another is in progress`() {
        // Given
        dashboardShows(homeWithHeating(true))
        coEvery { heatingApiClient.setEnabled("test-token", false) } coAnswers { awaitCancellation() }

        // When
        viewModel.setHeatingEnabled(false)
        viewModel.setHeatingEnabled(false)
        testScope.runCurrent()

        // Then
        coVerify(exactly = 1) { heatingApiClient.setEnabled(any(), any()) }
        successState() shouldBe HomeUiState.Success(homeWithHeating(true), pendingHeatingEnabled = false)
    }

    @Test
    fun `should show a stream event that arrives during the command and keep waiting`() {
        // Given
        dashboardShows(homeWithHeating(true))
        coEvery { heatingApiClient.setEnabled("test-token", false) } coAnswers { awaitCancellation() }
        viewModel.setHeatingEnabled(false)
        testScope.runCurrent()
        val updatedHome = homeWithHeating(false).copy(
            areas = listOf(
                anArea(
                    name = "Soggiorno",
                    measurements = anAreaMeasurements(
                        heating = aHeatingMeasurements(currentTemperature = FieldResult.Success(20.0))
                    )
                )
            )
        )

        // When
        streamSends(updatedHome)

        // Then
        successState() shouldBe HomeUiState.Success(updatedHome, pendingHeatingEnabled = false)
    }

    @Test
    fun `should report a failed switch-on and end the wait when the request fails`() {
        // Given
        dashboardShows(homeWithHeating(false))
        coEvery { heatingApiClient.setEnabled("test-token", true) } throws RuntimeException("Network error")

        // When
        viewModel.setHeatingEnabled(true)
        testScope.runCurrent()

        // Then
        successState() shouldBe HomeUiState.Success(
            homeWithHeating(false),
            pendingHeatingEnabled = null,
            switchOnFailed = true
        )
    }

    @Test
    fun `should report a failed switch-on when the backend does not respond within 3 minutes`() {
        // Given
        dashboardShows(homeWithHeating(false))
        coEvery { heatingApiClient.setEnabled("test-token", true) } coAnswers { awaitCancellation() }

        // When
        viewModel.setHeatingEnabled(true)
        testScope.runCurrent()
        testScope.advanceTimeBy(3.minutes - 1.milliseconds)

        // Then
        successState() shouldBe HomeUiState.Success(homeWithHeating(false), pendingHeatingEnabled = true)

        // When
        testScope.advanceTimeBy(2.milliseconds)

        // Then
        successState() shouldBe HomeUiState.Success(homeWithHeating(false), switchOnFailed = true)
    }

    @Test
    fun `should redirect to auth once and stop the stream when the command is unauthorized`() {
        // Given
        val redirects = collectRedirects()
        dashboardShows(homeWithHeating(false))
        coEvery { heatingApiClient.setEnabled("test-token", true) } returns SetHeatingEnabledResult.Unauthorized

        // When
        viewModel.setHeatingEnabled(true)
        testScope.runCurrent()

        // Then
        viewModel.uiState.value shouldBe HomeUiState.Unauthorized
        redirects.size shouldBe 1

        // When
        streamEvents.trySend(HomeStreamEvent.Unauthorized)
        testScope.runCurrent()

        // Then
        redirects.size shouldBe 1
    }

    private fun collectRedirects(): List<Unit> {
        val redirects = mutableListOf<Unit>()
        testScope.launch { viewModel.unauthorizedEvent.collect { redirects.add(it) } }
        testScope.runCurrent()
        return redirects
    }

    @Test
    fun `should redirect to auth once when the stream is unauthorized during a command`() {
        // Given
        val redirects = collectRedirects()
        dashboardShows(homeWithHeating(false))
        val response = CompletableDeferred<SetHeatingEnabledResult>()
        coEvery { heatingApiClient.setEnabled("test-token", true) } coAnswers { response.await() }
        viewModel.setHeatingEnabled(true)
        testScope.runCurrent()

        // When
        streamEvents.trySend(HomeStreamEvent.Unauthorized)
        testScope.runCurrent()
        response.complete(SetHeatingEnabledResult.Unauthorized)
        testScope.runCurrent()

        // Then
        viewModel.uiState.value shouldBe HomeUiState.Unauthorized
        redirects.size shouldBe 1
    }

    @Test
    fun `should redirect to auth when the token is missing at the time of the command`() {
        // Given
        val redirects = collectRedirects()
        dashboardShows(homeWithHeating(false))
        every { tokenRepository.getToken() } returns null

        // When
        viewModel.setHeatingEnabled(true)
        testScope.runCurrent()

        // Then
        viewModel.uiState.value shouldBe HomeUiState.Unauthorized
        redirects.size shouldBe 1
    }

    @Test
    fun `should keep the failed switch-on when a stream event says that heating is off`() {
        // Given
        dashboardShows(homeWithHeating(false))
        switchOnFails()

        // When
        streamSends(homeWithHeating(false))

        // Then
        successState().switchOnFailed shouldBe true
    }

    @Test
    fun `should clear the failed switch-on when a stream event says that heating is on`() {
        // Given
        dashboardShows(homeWithHeating(false))
        switchOnFails()

        // When
        streamSends(homeWithHeating(true))

        // Then
        successState() shouldBe HomeUiState.Success(homeWithHeating(true), switchOnFailed = false)
    }

    @Test
    fun `should not report a failed switch-on when the stream already said that heating is on`() {
        // Given
        dashboardShows(homeWithHeating(false))
        val response = CompletableDeferred<SetHeatingEnabledResult>()
        coEvery { heatingApiClient.setEnabled("test-token", true) } coAnswers { response.await() }
        viewModel.setHeatingEnabled(true)
        testScope.runCurrent()
        streamSends(homeWithHeating(true))

        // When
        response.completeExceptionally(RuntimeException("Network error"))
        testScope.runCurrent()

        // Then
        successState() shouldBe HomeUiState.Success(homeWithHeating(true), switchOnFailed = false)
    }

    @Test
    fun `should clear the failed switch-on when the user closes the message`() {
        // Given
        dashboardShows(homeWithHeating(false))
        switchOnFails()

        // When
        viewModel.dismissSwitchOnFailure()

        // Then
        successState() shouldBe HomeUiState.Success(homeWithHeating(false), switchOnFailed = false)
    }

    @Test
    fun `should clear the failed switch-on as soon as a new command starts`() {
        // Given
        dashboardShows(homeWithHeating(false))
        switchOnFails()
        coEvery { heatingApiClient.setEnabled("test-token", true) } coAnswers { awaitCancellation() }

        // When
        viewModel.setHeatingEnabled(true)
        testScope.runCurrent()

        // Then
        successState() shouldBe HomeUiState.Success(
            homeWithHeating(false),
            pendingHeatingEnabled = true,
            switchOnFailed = false
        )
    }

    @Test
    fun `should warn about the heaters that did not confirm the switch-off`() {
        // Given
        dashboardShows(homeWithHeating(true))
        coEvery { heatingApiClient.setEnabled("test-token", false) } returns
            confirmed(false, failedHeaters = listOf("3f1c9a52-6a1e-4c0b-9d7e-2b8f4e1a7c60"))

        // When
        viewModel.setHeatingEnabled(false)
        testScope.runCurrent()

        // Then
        successState() shouldBe HomeUiState.Success(
            homeWithHeating(false),
            switchOffWarning = SwitchOffWarning.HeatersNotConfirmed(count = 1)
        )
    }

    @Test
    fun `should warn that the switch-off is not confirmed when the request fails even if heating is already off`() {
        // Given
        dashboardShows(homeWithHeating(true))
        val response = CompletableDeferred<SetHeatingEnabledResult>()
        coEvery { heatingApiClient.setEnabled("test-token", false) } coAnswers { response.await() }
        viewModel.setHeatingEnabled(false)
        testScope.runCurrent()
        streamSends(homeWithHeating(false))

        // When
        response.completeExceptionally(RuntimeException("Network error"))
        testScope.runCurrent()

        // Then
        successState() shouldBe HomeUiState.Success(
            homeWithHeating(false),
            switchOffWarning = SwitchOffWarning.CommandNotConfirmed
        )
    }

    @Test
    fun `should warn that the switch-off is not confirmed when the backend does not respond within 3 minutes`() {
        // Given
        dashboardShows(homeWithHeating(true))
        coEvery { heatingApiClient.setEnabled("test-token", false) } coAnswers { awaitCancellation() }

        // When
        viewModel.setHeatingEnabled(false)
        testScope.advanceTimeBy(3.minutes + 1.milliseconds)

        // Then
        successState() shouldBe HomeUiState.Success(
            homeWithHeating(true),
            switchOffWarning = SwitchOffWarning.CommandNotConfirmed
        )
    }

    @Test
    fun `should keep the switch-off warning when a new stream event arrives`() {
        // Given
        dashboardShows(homeWithHeating(true))
        switchOffLeavesOneHeaterUnconfirmed()

        // When
        streamSends(homeWithHeating(false))

        // Then
        successState().switchOffWarning shouldBe SwitchOffWarning.HeatersNotConfirmed(count = 1)
    }

    @Test
    fun `should keep the switch-off warning next to a failed switch-on`() {
        // Given
        dashboardShows(homeWithHeating(true))
        switchOffLeavesOneHeaterUnconfirmed()

        // When
        switchOnFails()

        // Then
        successState() shouldBe HomeUiState.Success(
            homeWithHeating(false),
            switchOnFailed = true,
            switchOffWarning = SwitchOffWarning.HeatersNotConfirmed(count = 1)
        )
    }

    @Test
    fun `should clear the switch-off warning when a new switch-off reaches every heater`() {
        // Given
        dashboardShows(homeWithHeating(true))
        switchOffLeavesOneHeaterUnconfirmed()
        coEvery { heatingApiClient.setEnabled("test-token", false) } returns confirmed(false, failedHeaters = emptyList())

        // When
        viewModel.setHeatingEnabled(false)
        testScope.runCurrent()

        // Then
        successState() shouldBe HomeUiState.Success(homeWithHeating(false), switchOffWarning = null)
    }

    @Test
    fun `should clear the switch-off warning when the backend confirms the switch-on`() {
        // Given
        dashboardShows(homeWithHeating(true))
        switchOffLeavesOneHeaterUnconfirmed()
        coEvery { heatingApiClient.setEnabled("test-token", true) } returns confirmed(true)

        // When
        viewModel.setHeatingEnabled(true)
        testScope.runCurrent()

        // Then
        successState() shouldBe HomeUiState.Success(homeWithHeating(true), switchOffWarning = null)
    }

    @Test
    fun `should keep the switch-off warning when a stream event says that heating never went off`() {
        // Given
        dashboardShows(homeWithHeating(true))
        coEvery { heatingApiClient.setEnabled("test-token", false) } throws RuntimeException("Network error")
        viewModel.setHeatingEnabled(false)
        testScope.runCurrent()

        // When
        streamSends(homeWithHeating(true))

        // Then
        successState() shouldBe HomeUiState.Success(
            homeWithHeating(true),
            switchOffWarning = SwitchOffWarning.CommandNotConfirmed
        )
    }

    @Test
    fun `should clear the switch-off warning when the stream says that heating was switched on again`() {
        // Given
        dashboardShows(homeWithHeating(true))
        switchOffLeavesOneHeaterUnconfirmed()

        // When
        streamSends(homeWithHeating(true))

        // Then
        successState() shouldBe HomeUiState.Success(homeWithHeating(true), switchOffWarning = null)
    }

    @Test
    fun `should clear the switch-off warning when the user closes it`() {
        // Given
        dashboardShows(homeWithHeating(true))
        switchOffLeavesOneHeaterUnconfirmed()

        // When
        viewModel.dismissSwitchOffWarning()

        // Then
        successState() shouldBe HomeUiState.Success(homeWithHeating(false), switchOffWarning = null)
    }

    private fun dashboardShows(home: HomeResponse) {
        viewModel.connectStream()
        streamSends(home)
    }

    private fun streamSends(home: HomeResponse) {
        streamEvents.trySend(HomeStreamEvent.Data(home))
        testScope.runCurrent()
    }

    private fun switchOnFails() {
        coEvery { heatingApiClient.setEnabled("test-token", true) } throws RuntimeException("Network error")
        viewModel.setHeatingEnabled(true)
        testScope.runCurrent()
        successState().switchOnFailed shouldBe true
    }

    private fun switchOffLeavesOneHeaterUnconfirmed() {
        coEvery { heatingApiClient.setEnabled("test-token", false) } returns
            confirmed(false, failedHeaters = listOf("3f1c9a52-6a1e-4c0b-9d7e-2b8f4e1a7c60"))
        viewModel.setHeatingEnabled(false)
        testScope.runCurrent()
        successState().switchOffWarning shouldBe SwitchOffWarning.HeatersNotConfirmed(count = 1)
    }

    private fun successState() = assertIs<HomeUiState.Success>(viewModel.uiState.value)
}

private fun homeWithHeating(active: Boolean) =
    aHomeResponse().copy(globalState = aGlobalState(heatingActive = FieldResult.Success(active)))

private fun confirmed(enabled: Boolean, failedHeaters: List<String> = emptyList()) =
    SetHeatingEnabledResult.Success(enabled = enabled, failedHeaters = failedHeaters)
