package org.agrfesta.sh.ui.api

sealed class SetHeatingStrategyResult {
    data class Success(val strategy: HeatingStrategy) : SetHeatingStrategyResult()
    data object Unauthorized : SetHeatingStrategyResult()
}
