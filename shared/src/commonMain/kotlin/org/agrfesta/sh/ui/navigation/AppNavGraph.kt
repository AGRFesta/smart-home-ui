package org.agrfesta.sh.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.savedstate.read
import org.agrfesta.sh.ui.area.AreaDetailScreen
import org.agrfesta.sh.ui.auth.AuthScreen
import org.agrfesta.sh.ui.auth.AuthViewModel
import org.agrfesta.sh.ui.home.HomeScreen
import org.agrfesta.sh.ui.home.HomeViewModel

@Composable
fun AppNavGraph(
    startDestination: String = Routes.HOME,
    authViewModel: AuthViewModel,
    homeViewModel: HomeViewModel,
    areaDetailViewModelFactory: AreaDetailViewModelFactory,
) {
    val navController = rememberNavController()
    var tokenInvalid by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(authViewModel) {
        authViewModel.navigationEvent.collect {
            tokenInvalid = false
            navController.navigate(Routes.HOME) {
                popUpTo(Routes.AUTH) { inclusive = true }
            }
        }
    }
    LaunchedEffect(homeViewModel) {
        homeViewModel.unauthorizedEvent.collect {
            tokenInvalid = true
            navController.navigate(Routes.AUTH) {
                popUpTo(Routes.HOME) { inclusive = true }
                // The token can be rejected twice in a row, by the stream of the recreated screen too.
                launchSingleTop = true
            }
        }
    }
    NavHost(navController = navController, startDestination = startDestination) {
        composable(Routes.HOME) {
            HomeScreen(
                viewModel = homeViewModel,
                onAreaClick = { areaId ->
                    // A second tap can arrive before the dashboard leaves the screen: it would open the detail twice.
                    if (navController.currentDestination?.route == Routes.HOME) {
                        navController.navigate(Routes.areaDetail(areaId))
                    }
                }
            )
        }
        composable(Routes.AREA_DETAIL) { entry ->
            val areaId = checkNotNull(entry.arguments?.read { getStringOrNull(Routes.AREA_ID) })
            // Android can reopen the app here, without passing from the dashboard that opens the stream.
            LaunchedEffect(homeViewModel) { homeViewModel.connectStream() }
            // Tied to this entry of the back stack: it survives a rotation and ends when the user goes back.
            val holder = viewModel { AreaDetailViewModelHolder(areaId, areaDetailViewModelFactory) }
            AreaDetailScreen(
                viewModel = holder.areaDetailViewModel,
                onBack = { navController.popBackStack(Routes.HOME, inclusive = false) }
            )
        }
        composable(Routes.AUTH) {
            AuthScreen(viewModel = authViewModel, tokenInvalid = tokenInvalid)
        }
    }
}

private class AreaDetailViewModelHolder(areaId: String, factory: AreaDetailViewModelFactory) : ViewModel() {
    val areaDetailViewModel = factory.create(areaId, viewModelScope)
}
