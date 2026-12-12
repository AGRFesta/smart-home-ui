package org.agrfesta.sh.ui

import org.agrfesta.sh.ui.api.HeatingApiClient
import org.agrfesta.sh.ui.api.HeatingStrategy
import org.agrfesta.sh.ui.api.SetHeatingEnabledResult
import org.agrfesta.sh.ui.api.SetHeatingStrategyResult

class FakeHeatingApiClient : HeatingApiClient {
    override suspend fun setEnabled(token: String, enabled: Boolean): SetHeatingEnabledResult =
        SetHeatingEnabledResult.Success(enabled = enabled, failedHeaters = emptyList())

    override suspend fun setStrategy(token: String, strategy: HeatingStrategy): SetHeatingStrategyResult =
        SetHeatingStrategyResult.Success(strategy)
}
