package org.agrfesta.sh.ui.api

interface HeatingApiClient {
    suspend fun setEnabled(token: String, enabled: Boolean): SetHeatingEnabledResult
    suspend fun setStrategy(token: String, strategy: HeatingStrategy): SetHeatingStrategyResult
    suspend fun fetchProfiles(token: String): HeatingProfilesResult
}
