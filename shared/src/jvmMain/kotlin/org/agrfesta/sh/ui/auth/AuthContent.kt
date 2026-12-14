package org.agrfesta.sh.ui.auth

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

// No app runs on the JVM target: this only lets the shared tests compile and reach the auth screen.
@Composable
actual fun AuthContent(onTokenSaved: (String) -> Unit, tokenInvalid: Boolean) {
    Box(modifier = Modifier.fillMaxSize()) {
        if (tokenInvalid) {
            Text(TOKEN_INVALID_MESSAGE)
        }
    }
}
