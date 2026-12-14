package org.agrfesta.sh.ui.auth

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag

internal const val TOKEN_INVALID_MESSAGE = "Token non valido, inseriscine uno nuovo."

@Composable
fun AuthScreen(viewModel: AuthViewModel, tokenInvalid: Boolean = false) {
    Box(modifier = Modifier.testTag("auth_screen")) {
        AuthContent(onTokenSaved = viewModel::saveToken, tokenInvalid = tokenInvalid)
    }
}

@Composable
expect fun AuthContent(onTokenSaved: (String) -> Unit, tokenInvalid: Boolean = false)
