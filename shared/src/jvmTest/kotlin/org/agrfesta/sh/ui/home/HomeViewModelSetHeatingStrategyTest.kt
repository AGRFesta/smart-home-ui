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
import org.agrfesta.sh.ui.api.HeatingStrategy
import org.agrfesta.sh.ui.api.HomeResponse
import org.agrfesta.sh.ui.api.HomeStreamApiClient
import org.agrfesta.sh.ui.api.HomeStreamEvent
import org.agrfesta.sh.ui.api.SetHeatingEnabledResult
import org.agrfesta.sh.ui.api.SetHeatingStrategyResult
import org.agrfesta.sh.ui.platform.TokenRepository
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelSetHeatingStrategyTest {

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
    fun `should report ECONOMY when the backend confirms the change from COMFORT`() {
        // Given
        dashboardShows(homeWithStrategy("COMFORT"))
        coEvery { heatingApiClient.setStrategy("test-token", HeatingStrategy.ECONOMY) } returns
            SetHeatingStrategyResult.Success(HeatingStrategy.ECONOMY)

        // When
        viewModel.setHeatingStrategy(HeatingStrategy.ECONOMY)
        testScope.runCurrent()

        // Then
        successState() shouldBe HomeUiState.Success(homeWithStrategy("ECONOMY"))
    }

    @Test
    fun `should report COMFORT when the backend confirms the change from ECONOMY`() {
        // Given
        dashboardShows(homeWithStrategy("ECONOMY"))
        coEvery { heatingApiClient.setStrategy("test-token", HeatingStrategy.COMFORT) } returns
            SetHeatingStrategyResult.Success(HeatingStrategy.COMFORT)

        // When
        viewModel.setHeatingStrategy(HeatingStrategy.COMFORT)
        testScope.runCurrent()

        // Then
        successState() shouldBe HomeUiState.Success(homeWithStrategy("COMFORT"))
    }

    @Test
    fun `should report the chosen strategy when none was set before`() {
        // Given
        dashboardShows(homeWithStrategy(null))
        coEvery { heatingApiClient.setStrategy("test-token", HeatingStrategy.ECONOMY) } returns
            SetHeatingStrategyResult.Success(HeatingStrategy.ECONOMY)

        // When
        viewModel.setHeatingStrategy(HeatingStrategy.ECONOMY)
        testScope.runCurrent()

        // Then
        successState() shouldBe HomeUiState.Success(homeWithStrategy("ECONOMY"))
    }

    @Test
    fun `should keep the previous strategy and the wait until the backend responds even if a stream event arrives`() {
        // Given
        dashboardShows(homeWithStrategy("COMFORT"))
        val response = changeToEconomyWaits()
        viewModel.setHeatingStrategy(HeatingStrategy.ECONOMY)
        testScope.runCurrent()

        // When
        streamSends(homeWithStrategy("COMFORT"))

        // Then
        successState() shouldBe
            HomeUiState.Success(homeWithStrategy("COMFORT"), pendingStrategy = HeatingStrategy.ECONOMY)

        // When
        response.complete(SetHeatingStrategyResult.Success(HeatingStrategy.ECONOMY))
        testScope.runCurrent()

        // Then
        successState() shouldBe HomeUiState.Success(homeWithStrategy("ECONOMY"), pendingStrategy = null)
    }

    @Test
    fun `should send a single request when a choice arrives while another is in progress`() {
        // Given
        dashboardShows(homeWithStrategy("COMFORT"))
        coEvery { heatingApiClient.setStrategy("test-token", HeatingStrategy.ECONOMY) } coAnswers { awaitCancellation() }

        // When
        viewModel.setHeatingStrategy(HeatingStrategy.ECONOMY)
        viewModel.setHeatingStrategy(HeatingStrategy.ECONOMY)
        testScope.runCurrent()

        // Then
        coVerify(exactly = 1) { heatingApiClient.setStrategy(any(), any()) }
        successState().pendingStrategy shouldBe HeatingStrategy.ECONOMY
    }

    @Test
    fun `should keep the previous strategy and report the failure when the request fails`() {
        // Given
        dashboardShows(homeWithStrategy("COMFORT"))
        coEvery { heatingApiClient.setStrategy("test-token", HeatingStrategy.ECONOMY) } throws
            RuntimeException("Network error")

        // When
        viewModel.setHeatingStrategy(HeatingStrategy.ECONOMY)
        testScope.runCurrent()

        // Then
        successState() shouldBe HomeUiState.Success(
            homeWithStrategy("COMFORT"),
            pendingStrategy = null,
            failedStrategy = HeatingStrategy.ECONOMY
        )
    }

    @Test
    fun `should report the failure when the backend does not respond within 15 seconds`() {
        // Given
        dashboardShows(homeWithStrategy("COMFORT"))
        coEvery { heatingApiClient.setStrategy("test-token", HeatingStrategy.ECONOMY) } coAnswers { awaitCancellation() }

        // When
        viewModel.setHeatingStrategy(HeatingStrategy.ECONOMY)
        testScope.runCurrent()
        testScope.advanceTimeBy(15.seconds - 1.milliseconds)

        // Then
        successState() shouldBe
            HomeUiState.Success(homeWithStrategy("COMFORT"), pendingStrategy = HeatingStrategy.ECONOMY)

        // When
        testScope.advanceTimeBy(2.milliseconds)

        // Then
        successState() shouldBe
            HomeUiState.Success(homeWithStrategy("COMFORT"), failedStrategy = HeatingStrategy.ECONOMY)
    }

    @Test
    fun `should redirect to auth once and stop the stream when the change is unauthorized`() {
        // Given
        val redirects = collectRedirects()
        dashboardShows(homeWithStrategy("COMFORT"))
        coEvery { heatingApiClient.setStrategy("test-token", HeatingStrategy.ECONOMY) } returns
            SetHeatingStrategyResult.Unauthorized

        // When
        viewModel.setHeatingStrategy(HeatingStrategy.ECONOMY)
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

    @Test
    fun `should redirect to auth once when the stream is unauthorized during a change`() {
        // Given
        val redirects = collectRedirects()
        dashboardShows(homeWithStrategy("COMFORT"))
        val response = changeToEconomyWaits()
        viewModel.setHeatingStrategy(HeatingStrategy.ECONOMY)
        testScope.runCurrent()

        // When
        streamEvents.trySend(HomeStreamEvent.Unauthorized)
        testScope.runCurrent()
        response.complete(SetHeatingStrategyResult.Unauthorized)
        testScope.runCurrent()

        // Then
        viewModel.uiState.value shouldBe HomeUiState.Unauthorized
        redirects.size shouldBe 1
    }

    @Test
    fun `should redirect to auth when the token is missing at the time of the change`() {
        // Given
        val redirects = collectRedirects()
        dashboardShows(homeWithStrategy("COMFORT"))
        every { tokenRepository.getToken() } returns null

        // When
        viewModel.setHeatingStrategy(HeatingStrategy.ECONOMY)
        testScope.runCurrent()

        // Then
        viewModel.uiState.value shouldBe HomeUiState.Unauthorized
        redirects.size shouldBe 1
    }

    @Test
    fun `should keep the failure when a stream event arrives with the previous strategy`() {
        // Given
        dashboardShows(homeWithStrategy("COMFORT"))
        changeToEconomyFails()

        // When
        streamSends(homeWithStrategy("COMFORT"))

        // Then
        successState().failedStrategy shouldBe HeatingStrategy.ECONOMY
    }

    @Test
    fun `should clear the failure when the user closes the message`() {
        // Given
        dashboardShows(homeWithStrategy("COMFORT"))
        changeToEconomyFails()

        // When
        viewModel.dismissStrategyFailure()

        // Then
        successState() shouldBe HomeUiState.Success(homeWithStrategy("COMFORT"), failedStrategy = null)
    }

    @Test
    fun `should clear the failure as soon as a new change starts`() {
        // Given
        dashboardShows(homeWithStrategy("COMFORT"))
        changeToEconomyFails()
        coEvery { heatingApiClient.setStrategy("test-token", HeatingStrategy.ECONOMY) } coAnswers { awaitCancellation() }

        // When
        viewModel.setHeatingStrategy(HeatingStrategy.ECONOMY)
        testScope.runCurrent()

        // Then
        successState() shouldBe HomeUiState.Success(
            homeWithStrategy("COMFORT"),
            pendingStrategy = HeatingStrategy.ECONOMY,
            failedStrategy = null
        )
    }

    @Test
    fun `should clear the failure when a stream event reports the requested strategy`() {
        // Given
        dashboardShows(homeWithStrategy("COMFORT"))
        changeToEconomyFails()

        // When
        streamSends(homeWithStrategy("ECONOMY"))

        // Then
        successState() shouldBe HomeUiState.Success(homeWithStrategy("ECONOMY"), failedStrategy = null)
    }

    @Test
    fun `should not report a failure when the stream already reported the requested strategy`() {
        // Given
        dashboardShows(homeWithStrategy("COMFORT"))
        val response = changeToEconomyWaits()
        viewModel.setHeatingStrategy(HeatingStrategy.ECONOMY)
        testScope.runCurrent()
        streamSends(homeWithStrategy("ECONOMY"))

        // When
        response.completeExceptionally(RuntimeException("Network error"))
        testScope.runCurrent()

        // Then
        successState() shouldBe HomeUiState.Success(homeWithStrategy("ECONOMY"), failedStrategy = null)
    }

    @Test
    fun `should clear the failure when a stream event says that heating is off`() {
        // Given
        dashboardShows(homeWithStrategy("COMFORT", heatingActive = true))
        changeToEconomyFails()

        // When
        streamSends(homeWithStrategy("COMFORT", heatingActive = false))

        // Then
        successState() shouldBe
            HomeUiState.Success(homeWithStrategy("COMFORT", heatingActive = false), failedStrategy = null)
    }

    @Test
    fun `should not report a failure when the change fails with heating already off`() {
        // Given
        dashboardShows(homeWithStrategy("COMFORT", heatingActive = true))
        val response = changeToEconomyWaits()
        viewModel.setHeatingStrategy(HeatingStrategy.ECONOMY)
        testScope.runCurrent()
        streamSends(homeWithStrategy("COMFORT", heatingActive = false))

        // When
        response.completeExceptionally(RuntimeException("Network error"))
        testScope.runCurrent()

        // Then
        successState() shouldBe
            HomeUiState.Success(homeWithStrategy("COMFORT", heatingActive = false), failedStrategy = null)
    }

    @Test
    fun `should clear the failure when the backend confirms that heating is switched off`() {
        // Given
        dashboardShows(homeWithStrategy("COMFORT", heatingActive = true))
        changeToEconomyFails()
        coEvery { heatingApiClient.setEnabled("test-token", false) } returns
            SetHeatingEnabledResult.Success(enabled = false, failedHeaters = emptyList())

        // When
        viewModel.setHeatingEnabled(false)
        testScope.runCurrent()

        // Then
        successState() shouldBe
            HomeUiState.Success(homeWithStrategy("COMFORT", heatingActive = false), failedStrategy = null)
    }

    @Test
    fun `should complete both a heating command and a strategy change in progress together`() {
        // Given
        dashboardShows(homeWithStrategy("COMFORT", heatingActive = true))
        val heatingResponse = switchOffWaits()
        val strategyResponse = changeToEconomyWaits()

        // When
        viewModel.setHeatingEnabled(false)
        viewModel.setHeatingStrategy(HeatingStrategy.ECONOMY)
        testScope.runCurrent()

        // Then
        successState() shouldBe HomeUiState.Success(
            homeWithStrategy("COMFORT", heatingActive = true),
            pendingHeatingEnabled = false,
            pendingStrategy = HeatingStrategy.ECONOMY
        )

        // When
        strategyResponse.complete(SetHeatingStrategyResult.Success(HeatingStrategy.ECONOMY))
        testScope.runCurrent()

        // Then
        successState() shouldBe
            HomeUiState.Success(homeWithStrategy("ECONOMY", heatingActive = true), pendingHeatingEnabled = false)

        // When
        heatingResponse.complete(SetHeatingEnabledResult.Success(enabled = false, failedHeaters = emptyList()))
        testScope.runCurrent()

        // Then
        successState() shouldBe HomeUiState.Success(homeWithStrategy("ECONOMY", heatingActive = false))
    }

    @Test
    fun `should redirect to auth once when the strategy change is unauthorized before the heating command`() {
        // Given
        val redirects = collectRedirects()
        dashboardShows(homeWithStrategy("COMFORT"))
        val heatingResponse = switchOffWaits()
        val strategyResponse = changeToEconomyWaits()
        viewModel.setHeatingEnabled(false)
        viewModel.setHeatingStrategy(HeatingStrategy.ECONOMY)
        testScope.runCurrent()

        // When
        strategyResponse.complete(SetHeatingStrategyResult.Unauthorized)
        testScope.runCurrent()
        heatingResponse.complete(SetHeatingEnabledResult.Unauthorized)
        testScope.runCurrent()

        // Then
        viewModel.uiState.value shouldBe HomeUiState.Unauthorized
        redirects.size shouldBe 1
    }

    @Test
    fun `should redirect to auth once when the heating command is unauthorized before the strategy change`() {
        // Given
        val redirects = collectRedirects()
        dashboardShows(homeWithStrategy("COMFORT"))
        val heatingResponse = switchOffWaits()
        val strategyResponse = changeToEconomyWaits()
        viewModel.setHeatingEnabled(false)
        viewModel.setHeatingStrategy(HeatingStrategy.ECONOMY)
        testScope.runCurrent()

        // When
        heatingResponse.complete(SetHeatingEnabledResult.Unauthorized)
        testScope.runCurrent()
        strategyResponse.complete(SetHeatingStrategyResult.Unauthorized)
        testScope.runCurrent()

        // Then
        viewModel.uiState.value shouldBe HomeUiState.Unauthorized
        redirects.size shouldBe 1
    }

    private fun collectRedirects(): List<Unit> {
        val redirects = mutableListOf<Unit>()
        testScope.launch { viewModel.unauthorizedEvent.collect { redirects.add(it) } }
        testScope.runCurrent()
        return redirects
    }

    private fun dashboardShows(home: HomeResponse) {
        viewModel.connectStream()
        streamSends(home)
    }

    private fun streamSends(home: HomeResponse) {
        streamEvents.trySend(HomeStreamEvent.Data(home))
        testScope.runCurrent()
    }

    private fun changeToEconomyWaits() = CompletableDeferred<SetHeatingStrategyResult>().also { response ->
        coEvery { heatingApiClient.setStrategy("test-token", HeatingStrategy.ECONOMY) } coAnswers { response.await() }
    }

    private fun switchOffWaits() = CompletableDeferred<SetHeatingEnabledResult>().also { response ->
        coEvery { heatingApiClient.setEnabled("test-token", false) } coAnswers { response.await() }
    }

    private fun changeToEconomyFails() {
        coEvery { heatingApiClient.setStrategy("test-token", HeatingStrategy.ECONOMY) } throws
            RuntimeException("Network error")
        viewModel.setHeatingStrategy(HeatingStrategy.ECONOMY)
        testScope.runCurrent()
        successState().failedStrategy shouldBe HeatingStrategy.ECONOMY
    }

    private fun successState() = assertIs<HomeUiState.Success>(viewModel.uiState.value)
}

private fun homeWithStrategy(strategy: String?, heatingActive: Boolean = true) = aHomeResponse().copy(
    globalState = aGlobalState(
        heatingActive = FieldResult.Success(heatingActive),
        strategy = FieldResult.Success(strategy)
    )
)
