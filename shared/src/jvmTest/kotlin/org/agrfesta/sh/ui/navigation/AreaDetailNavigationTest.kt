package org.agrfesta.sh.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.agrfesta.sh.ui.api.AreaApiClient
import org.agrfesta.sh.ui.api.AreaHeatingProfileResult
import org.agrfesta.sh.ui.api.FieldResult
import org.agrfesta.sh.ui.api.HeatingApiClient
import org.agrfesta.sh.ui.api.HeatingProfile
import org.agrfesta.sh.ui.api.HeatingProfilesResult
import org.agrfesta.sh.ui.api.HeatingSchedule
import org.agrfesta.sh.ui.api.HeatingScheduleResult
import org.agrfesta.sh.ui.api.HomeStreamApiClient
import org.agrfesta.sh.ui.api.HomeStreamEvent
import org.agrfesta.sh.ui.api.SetAreaHeatingProfileResult
import org.agrfesta.sh.ui.api.TimeOfDay
import org.agrfesta.sh.ui.api.Weekday
import org.agrfesta.sh.ui.area.AreaDetailViewModel
import org.agrfesta.sh.ui.auth.AuthViewModel
import org.agrfesta.sh.ui.home.HomeViewModel
import org.agrfesta.sh.ui.home.aHeatingMeasurements
import org.agrfesta.sh.ui.home.aHomeResponse
import org.agrfesta.sh.ui.home.anArea
import org.agrfesta.sh.ui.home.anAreaMeasurements
import org.agrfesta.sh.ui.platform.TokenRepository
import org.agrfesta.sh.ui.platform.WeekMoment

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class AreaDetailNavigationTest {

    private val testScope = TestScope(UnconfinedTestDispatcher())
    private val stream = MutableSharedFlow<HomeStreamEvent>(replay = 1)
    private val homeStreamApiClient = mockk<HomeStreamApiClient>().also {
        every { it.streamHome("test-token") } returns stream
    }
    private val areaApiClient = mockk<AreaApiClient>().also {
        coEvery { it.fetchHeatingSchedule("test-token", "living-room") } returns aSchedule(temperature = 18.0)
        coEvery { it.fetchHeatingProfile("test-token", "living-room") } returns
            AreaHeatingProfileResult.Success(profileId = null)
    }
    private val heatingApiClient = mockk<HeatingApiClient>().also {
        coEvery { it.fetchProfiles("test-token") } returns HeatingProfilesResult.Success(emptyList())
    }
    private val tokenRepository = mockk<TokenRepository>().also { every { it.getToken() } returns "test-token" }
    private val authViewModel = AuthViewModel(tokenRepository, testScope)
    private val homeViewModel =
        HomeViewModel(homeStreamApiClient, heatingApiClient, tokenRepository, testScope)
    private val areaDetailViewModelFactory = AreaDetailViewModelFactory { areaId, _ ->
        AreaDetailViewModel(
            areaId = areaId,
            homeUiState = homeViewModel.uiState,
            homeUpdates = homeViewModel.homeUpdates,
            areaApiClient = areaApiClient,
            heatingApiClient = heatingApiClient,
            tokenRepository = tokenRepository,
            clock = { WeekMoment(Weekday.SATURDAY, TimeOfDay(9, 15)) },
            onTokenRejected = homeViewModel::rejectToken,
            scope = testScope
        )
    }

    @Test
    fun `should open the detail from the card, and follow the stream`() = runComposeUiTest {
        // Given
        streamSendsLivingRoom(temperature = 19.5)
        setContent { NavGraph() }

        // When
        onNodeWithText("Soggiorno").performClick()

        // Then
        onNodeWithText("Oggi, sabato").assertIsDisplayed()
        onNodeWithText("19.5°").assertIsDisplayed()
        onNodeWithTag("heating_switch").assertDoesNotExist()

        // When
        streamSendsLivingRoom(temperature = 20.0)

        // Then
        onNodeWithText("20.0°").assertIsDisplayed()
    }

    @Test
    fun `should show the last value at once when going back, with a single stream`() = runComposeUiTest {
        // Given
        streamSendsLivingRoom(temperature = 19.5)
        setContent { NavGraph() }
        onNodeWithText("Soggiorno").performClick()
        onNodeWithText("Oggi, sabato").assertIsDisplayed()
        streamSendsLivingRoom(temperature = 20.0)

        // When
        onNodeWithContentDescription("Indietro").performClick()

        // Then
        onNodeWithTag("heating_switch").assertIsDisplayed()
        onNodeWithText("20.0°").assertIsDisplayed()
        onNodeWithTag("home_loading_indicator").assertDoesNotExist()
        verify(exactly = 1) { homeStreamApiClient.streamHome(any()) }
    }

    @Test
    fun `should return to the dashboard when the stream no longer has the area`() = runComposeUiTest {
        // Given
        streamSendsLivingRoom(temperature = 19.5)
        setContent { NavGraph() }
        onNodeWithText("Soggiorno").performClick()
        onNodeWithText("Oggi, sabato").assertIsDisplayed()

        // When
        stream.tryEmit(HomeStreamEvent.Data(aHomeResponse().copy(areas = emptyList())))

        // Then
        onNodeWithTag("heating_switch").assertIsDisplayed()
        onNodeWithText("Soggiorno").assertDoesNotExist()
    }

    @Test
    fun `should return to the dashboard when the backend no longer finds the area`() = runComposeUiTest {
        // Given
        streamSendsLivingRoom(temperature = 19.5)
        coEvery { areaApiClient.fetchHeatingSchedule("test-token", "living-room") } returns
            HeatingScheduleResult.AreaNotFound
        setContent { NavGraph() }

        // When
        onNodeWithText("Soggiorno").performClick()

        // Then
        onNodeWithTag("heating_switch").assertIsDisplayed()
        onNodeWithContentDescription("Indietro").assertDoesNotExist()
    }

    @Test
    fun `should ask for the access when the token is rejected while reading the schedule`() = runComposeUiTest {
        // Given
        streamSendsLivingRoom(temperature = 19.5)
        coEvery { areaApiClient.fetchHeatingSchedule("test-token", "living-room") } returns
            HeatingScheduleResult.Unauthorized
        setContent { NavGraph() }

        // When
        onNodeWithText("Soggiorno").performClick()

        // Then
        onNodeWithTag("auth_screen").assertIsDisplayed()
        onNodeWithText("Token non valido, inseriscine uno nuovo.").assertIsDisplayed()
    }

    @Test
    fun `should read the schedule again when the area is opened again`() = runComposeUiTest {
        // Given
        streamSendsLivingRoom(temperature = 19.5)
        coEvery { areaApiClient.fetchHeatingSchedule("test-token", "living-room") } returnsMany
            listOf(aSchedule(temperature = 18.0), aSchedule(temperature = 16.0))
        setContent { NavGraph() }
        onNodeWithText("Soggiorno").performClick()
        onAllNodesWithText("18°").onFirst().assertIsDisplayed()
        onNodeWithContentDescription("Indietro").performClick()

        // When
        onNodeWithText("Soggiorno").performClick()

        // Then
        onAllNodesWithText("16°").onFirst().assertIsDisplayed()
        onAllNodesWithText("18°").assertCountEquals(0)
    }

    @Test
    fun `should show the chosen profile and its schedule after the confirmation of the backend`() = runComposeUiTest {
        // Given
        areaFollowsWork()
        streamSendsLivingRoom(temperature = 19.5)
        coEvery { areaApiClient.followHeatingProfile("test-token", "living-room", "frost") } returns
            SetAreaHeatingProfileResult.Success
        setContent { NavGraph() }
        onNodeWithText("Soggiorno").performClick()
        onAllNodesWithText("18°").onFirst().assertIsDisplayed()
        coEvery { areaApiClient.fetchHeatingSchedule("test-token", "living-room") } returns aSchedule(temperature = 7.0)

        // When
        onNodeWithText("Lavoro").performClick()
        onNodeWithText("Antigelo").performClick()

        // Then
        onNodeWithText("Antigelo").assertIsDisplayed()
        onNodeWithText("Lavoro").assertDoesNotExist()
        onAllNodesWithText("7°").onFirst().assertIsDisplayed()
        onAllNodesWithText("18°").assertCountEquals(0)
    }

    @Test
    fun `should ask for the access when the token is rejected while choosing a profile`() = runComposeUiTest {
        // Given
        areaFollowsWork()
        streamSendsLivingRoom(temperature = 19.5)
        coEvery { areaApiClient.followHeatingProfile("test-token", "living-room", "frost") } returns
            SetAreaHeatingProfileResult.Unauthorized
        setContent { NavGraph() }
        onNodeWithText("Soggiorno").performClick()

        // When
        onNodeWithText("Lavoro").performClick()
        onNodeWithText("Antigelo").performClick()

        // Then
        onNodeWithTag("auth_screen").assertIsDisplayed()
    }

    @Composable
    private fun NavGraph() = AppNavGraph(
        authViewModel = authViewModel,
        homeViewModel = homeViewModel,
        areaDetailViewModelFactory = areaDetailViewModelFactory
    )

    private fun streamSendsLivingRoom(temperature: Double) {
        val livingRoom = anArea(
            id = "living-room",
            name = "Soggiorno",
            measurements = anAreaMeasurements(
                heating = aHeatingMeasurements(
                    currentTemperature = FieldResult.Success(temperature),
                    targetTemperature = FieldResult.Success(18.0),
                    heaterOn = FieldResult.Success(false)
                )
            )
        )
        stream.tryEmit(HomeStreamEvent.Data(aHomeResponse().copy(areas = listOf(livingRoom))))
    }

    private fun areaFollowsWork() {
        coEvery { heatingApiClient.fetchProfiles("test-token") } returns HeatingProfilesResult.Success(
            listOf(HeatingProfile(id = "frost", name = "Antigelo"), HeatingProfile(id = "work", name = "Lavoro"))
        )
        coEvery { areaApiClient.fetchHeatingProfile("test-token", "living-room") } returns
            AreaHeatingProfileResult.Success(profileId = "work")
    }

    private fun aSchedule(temperature: Double) =
        HeatingScheduleResult.Success(HeatingSchedule(defaultTemperature = temperature, intervals = emptyList()))
}
