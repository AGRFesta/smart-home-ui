package org.agrfesta.sh.ui.api

sealed class HeatingProfilesResult {
    data class Success(val profiles: List<HeatingProfile>) : HeatingProfilesResult()
    data object Unauthorized : HeatingProfilesResult()
}
