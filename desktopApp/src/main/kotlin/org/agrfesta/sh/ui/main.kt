package org.agrfesta.sh.ui

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import java.nio.file.Path
import kotlinx.coroutines.MainScope
import org.agrfesta.sh.ui.api.KtorAreaApiClient
import org.agrfesta.sh.ui.api.KtorHeatingApiClient
import org.agrfesta.sh.ui.api.KtorHomeStreamApiClient
import org.agrfesta.sh.ui.area.AreaDetailViewModel
import org.agrfesta.sh.ui.auth.AuthViewModel
import org.agrfesta.sh.ui.home.HomeViewModel
import org.agrfesta.sh.ui.navigation.AreaDetailViewModelFactory
import org.agrfesta.sh.ui.navigation.PikestaApp
import org.agrfesta.sh.ui.platform.DesktopTokenRepository
import org.agrfesta.sh.ui.platform.DesktopWeekClock
import org.agrfesta.sh.ui.startup.StartupViewModel

fun main() = application {
    val scope = remember { MainScope() }
    val tokenRepository = remember {
        DesktopTokenRepository(Path.of(System.getProperty("user.home"), ".pikesta"))
    }
    val homeStreamApiClient = remember { KtorHomeStreamApiClient(baseUrl = BuildConfig.BASE_URL) }
    val heatingApiClient = remember { KtorHeatingApiClient(baseUrl = BuildConfig.BASE_URL) }
    val areaApiClient = remember { KtorAreaApiClient(baseUrl = BuildConfig.BASE_URL) }
    val weekClock = remember { DesktopWeekClock() }
    val startupViewModel = remember { StartupViewModel(tokenRepository, scope) }
    val authViewModel = remember { AuthViewModel(tokenRepository, scope) }
    val homeViewModel = remember { HomeViewModel(homeStreamApiClient, heatingApiClient, tokenRepository, scope) }
    val areaDetailViewModelFactory = remember {
        AreaDetailViewModelFactory { areaId, detailScope ->
            AreaDetailViewModel(
                areaId = areaId,
                homeUiState = homeViewModel.uiState,
                areaApiClient = areaApiClient,
                tokenRepository = tokenRepository,
                clock = weekClock,
                onTokenRejected = homeViewModel::rejectToken,
                scope = detailScope
            )
        }
    }
    startupViewModel.checkToken()

    val uiState by startupViewModel.uiState.collectAsState()

    Window(
        onCloseRequest = ::exitApplication,
        title = "Pikesta",
        icon = painterResource("icon.png"),
    ) {
        PikestaApp(
            uiState = uiState,
            authViewModel = authViewModel,
            homeViewModel = homeViewModel,
            areaDetailViewModelFactory = areaDetailViewModelFactory
        )
    }
}
