package org.agrfesta.sh.ui

import kotlinx.coroutines.CompletableDeferred
import org.agrfesta.sh.ui.api.HeatingApiClient
import org.agrfesta.sh.ui.api.HeatingProfile
import org.agrfesta.sh.ui.api.HeatingProfilesResult
import org.agrfesta.sh.ui.api.HeatingStrategy
import org.agrfesta.sh.ui.api.SetHeatingEnabledResult
import org.agrfesta.sh.ui.api.SetHeatingStrategyResult

/** A heating command waits until the test completes [setEnabledResult]. */
class FakeHeatingApiClient : HeatingApiClient {
    val setEnabledRequests = mutableListOf<Boolean>()
    val setEnabledResult = CompletableDeferred<SetHeatingEnabledResult>()

    override suspend fun setEnabled(token: String, enabled: Boolean): SetHeatingEnabledResult {
        setEnabledRequests += enabled
        return setEnabledResult.await()
    }

    override suspend fun setStrategy(token: String, strategy: HeatingStrategy): SetHeatingStrategyResult =
        SetHeatingStrategyResult.Success(strategy)

    override suspend fun fetchProfiles(token: String): HeatingProfilesResult = HeatingProfilesResult.Success(
        listOf(HeatingProfile(id = "frost", name = "Antigelo"), HeatingProfile(id = "work", name = "Lavoro"))
    )
}
