package org.agrfesta.sh.ui

import org.agrfesta.sh.ui.api.HeatingApiClient
import org.agrfesta.sh.ui.api.SetHeatingEnabledResult

class FakeHeatingApiClient : HeatingApiClient {
    override suspend fun setEnabled(token: String, enabled: Boolean): SetHeatingEnabledResult =
        SetHeatingEnabledResult.Success(enabled = enabled, failedHeaters = emptyList())
}
