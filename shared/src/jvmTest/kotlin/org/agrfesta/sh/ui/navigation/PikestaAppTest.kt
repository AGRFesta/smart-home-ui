package org.agrfesta.sh.ui.navigation

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.agrfesta.sh.ui.api.HeatingApiClient
import org.agrfesta.sh.ui.api.HomeStreamApiClient
import org.agrfesta.sh.ui.auth.AuthViewModel
import org.agrfesta.sh.ui.home.HomeViewModel
import org.agrfesta.sh.ui.platform.TokenRepository
import org.agrfesta.sh.ui.startup.StartupUiState
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class PikestaAppTest {

    private val noAreaDetail = AreaDetailViewModelFactory { _, _ -> error("No area is opened in these tests") }
    private val authViewModel = AuthViewModel(
        mockk<TokenRepository>(relaxed = true),
        TestScope(UnconfinedTestDispatcher())
    )
    private val homeViewModel = HomeViewModel(
        mockk<HomeStreamApiClient>().also { every { it.streamHome(any()) } returns flow { awaitCancellation() } },
        mockk<HeatingApiClient>(),
        mockk<TokenRepository>().also { every { it.getToken() } returns "test-token" },
        TestScope(UnconfinedTestDispatcher())
    )

    @Test
    fun `should show home screen when startup state is TokenPresent`() = runComposeUiTest {
        // When
        setContent { PikestaApp(uiState = StartupUiState.TokenPresent, authViewModel = authViewModel, homeViewModel = homeViewModel, areaDetailViewModelFactory = noAreaDetail) }

        // Then
        onNodeWithTag("home_loading_indicator").assertIsDisplayed()
    }

    @Test
    fun `should show auth screen when startup state is TokenAbsent`() = runComposeUiTest {
        // When
        setContent { PikestaApp(uiState = StartupUiState.TokenAbsent, authViewModel = authViewModel, homeViewModel = homeViewModel, areaDetailViewModelFactory = noAreaDetail) }

        // Then
        onNodeWithTag("auth_screen").assertIsDisplayed()
    }

    @Test
    fun `should show loading indicator when startup state is Loading`() = runComposeUiTest {
        // When
        setContent { PikestaApp(uiState = StartupUiState.Loading, authViewModel = authViewModel, homeViewModel = homeViewModel, areaDetailViewModelFactory = noAreaDetail) }

        // Then
        onNodeWithTag("loading_indicator").assertIsDisplayed()
    }
}
