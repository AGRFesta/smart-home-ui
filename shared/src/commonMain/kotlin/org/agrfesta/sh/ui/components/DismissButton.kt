package org.agrfesta.sh.ui.components

import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import smart_home_ui.shared.generated.resources.Res
import smart_home_ui.shared.generated.resources.ic_close

/** The `✕` that closes a message: [description] tells a screen reader which one. */
@Composable
internal fun DismissButton(description: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        TextIcon(icon = Res.drawable.ic_close, description = description)
    }
}
