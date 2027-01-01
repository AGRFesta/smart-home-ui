package org.agrfesta.sh.ui.api

sealed class AreaHeatingProfileResult {
    /** [profileId] is null when the area follows no profile. */
    data class Success(val profileId: String?) : AreaHeatingProfileResult()
    data object Unauthorized : AreaHeatingProfileResult()
}
