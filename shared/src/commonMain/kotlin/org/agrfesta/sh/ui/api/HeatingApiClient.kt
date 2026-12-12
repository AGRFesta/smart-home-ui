package org.agrfesta.sh.ui.api

interface HeatingApiClient {
    suspend fun setEnabled(token: String, enabled: Boolean): SetHeatingEnabledResult
}
