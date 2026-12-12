package org.agrfesta.sh.ui.home

import org.agrfesta.sh.ui.api.HomeResponse

enum class ConnectionState { Connected, Reconnecting }

/** Why some heaters may still be on after a switch-off. */
sealed class SwitchOffWarning {
    data class HeatersNotConfirmed(val count: Int) : SwitchOffWarning()
    data object CommandNotConfirmed : SwitchOffWarning()
}

sealed class HomeUiState {
    data object Loading : HomeUiState()
    data class Success(
        val data: HomeResponse,
        val connectionState: ConnectionState = ConnectionState.Connected,
        // The value requested by the heating command in progress, null when there is none.
        val pendingHeatingEnabled: Boolean? = null,
        val switchOnFailed: Boolean = false,
        val switchOffWarning: SwitchOffWarning? = null,
    ) : HomeUiState()
    data object Unauthorized : HomeUiState()
    data class Error(val message: String) : HomeUiState()
}
