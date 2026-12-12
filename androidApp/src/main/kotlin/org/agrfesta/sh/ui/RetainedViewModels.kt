package org.agrfesta.sh.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import org.agrfesta.sh.ui.auth.AuthViewModel
import org.agrfesta.sh.ui.home.HomeViewModel
import org.agrfesta.sh.ui.startup.StartupViewModel

/**
 * Keeps the screen ViewModels, and the work they have in progress, when Android recreates the activity.
 * Their scope ends only when the activity is closed for good.
 */
class RetainedViewModels(deps: AppDependencies) : ViewModel() {
    val startupViewModel = StartupViewModel(deps.tokenRepository, viewModelScope)
    val authViewModel = AuthViewModel(deps.tokenRepository, viewModelScope)
    val homeViewModel = HomeViewModel(
        deps.homeStreamApiClient,
        deps.heatingApiClient,
        deps.tokenRepository,
        viewModelScope
    )

    init {
        startupViewModel.checkToken()
    }
}
