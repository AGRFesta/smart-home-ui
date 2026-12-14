package org.agrfesta.sh.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import org.agrfesta.sh.ui.auth.AuthViewModel
import org.agrfesta.sh.ui.home.HomeViewModel
import org.agrfesta.sh.ui.startup.StartupUiState
import org.agrfesta.sh.ui.theme.PikestaTheme

@Composable
fun PikestaApp(
    uiState: StartupUiState,
    authViewModel: AuthViewModel,
    homeViewModel: HomeViewModel,
    areaDetailViewModelFactory: AreaDetailViewModelFactory,
) {
    @Composable
    fun NavGraph(startDestination: String) = AppNavGraph(
        startDestination = startDestination,
        authViewModel = authViewModel,
        homeViewModel = homeViewModel,
        areaDetailViewModelFactory = areaDetailViewModelFactory
    )
    PikestaTheme {
        when (uiState) {
            StartupUiState.TokenPresent -> NavGraph(startDestination = Routes.HOME)
            StartupUiState.TokenAbsent -> NavGraph(startDestination = Routes.AUTH)
            StartupUiState.Loading -> InitialWait()
        }
    }
}

@Composable
private fun InitialWait() {
    Surface {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(modifier = Modifier.testTag("loading_indicator"))
        }
    }
}
