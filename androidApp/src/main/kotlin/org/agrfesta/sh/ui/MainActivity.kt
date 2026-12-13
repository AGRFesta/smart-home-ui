package org.agrfesta.sh.ui

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import org.agrfesta.sh.ui.api.KtorAreaApiClient
import org.agrfesta.sh.ui.api.KtorHeatingApiClient
import org.agrfesta.sh.ui.api.KtorHomeStreamApiClient
import org.agrfesta.sh.ui.navigation.PikestaApp
import org.agrfesta.sh.ui.platform.AndroidTokenRepository
import org.agrfesta.sh.ui.platform.AndroidWeekClock

class MainActivity : ComponentActivity() {

    companion object {
        internal var dependencyFactory: ((Context) -> AppDependencies)? = null
    }

    private val retained: RetainedViewModels by viewModels {
        viewModelFactory { initializer { RetainedViewModels(createDependencies()) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            val uiState by retained.startupViewModel.uiState.collectAsState()
            PikestaApp(
                uiState = uiState,
                authViewModel = retained.authViewModel,
                homeViewModel = retained.homeViewModel,
                areaDetailViewModelFactory = retained.areaDetailViewModelFactory
            )
        }
    }

    private fun createDependencies() = dependencyFactory?.invoke(applicationContext) ?: AppDependencies(
        tokenRepository = AndroidTokenRepository(applicationContext),
        homeStreamApiClient = KtorHomeStreamApiClient(baseUrl = BuildConfig.BASE_URL),
        heatingApiClient = KtorHeatingApiClient(baseUrl = BuildConfig.BASE_URL),
        areaApiClient = KtorAreaApiClient(baseUrl = BuildConfig.BASE_URL),
        weekClock = AndroidWeekClock(),
    )
}
