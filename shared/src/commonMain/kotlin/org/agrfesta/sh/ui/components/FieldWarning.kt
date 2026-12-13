package org.agrfesta.sh.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag

/** Takes the place of a value that the backend could not provide. */
@Composable
internal fun FieldWarning(tag: String) {
    Text(
        text = "⚠",
        modifier = Modifier.testTag(tag),
        color = MaterialTheme.colorScheme.error
    )
}
