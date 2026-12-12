package org.agrfesta.sh.ui.api

sealed class SetHeatingEnabledResult {
    data class Success(val enabled: Boolean, val failedHeaters: List<String>) : SetHeatingEnabledResult()
    data object Unauthorized : SetHeatingEnabledResult()
}
