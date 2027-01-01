package org.agrfesta.sh.ui.api

sealed class SetAreaHeatingProfileResult {
    data object Success : SetAreaHeatingProfileResult()
    data object Unauthorized : SetAreaHeatingProfileResult()
}
