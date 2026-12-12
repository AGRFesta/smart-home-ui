package org.agrfesta.sh.ui.home

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.agrfesta.sh.ui.api.FieldResult
import org.agrfesta.sh.ui.api.HomeStreamApiClient
import org.agrfesta.sh.ui.api.HomeStreamEvent
import org.agrfesta.sh.ui.platform.TokenRepository
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class HomeScreenIntegrationTest {

    private val homeStreamApiClient = mockk<HomeStreamApiClient>()
    private val viewModel = HomeViewModel(
        homeStreamApiClient,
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
}
