package org.agrfesta.sh.ui.components

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import org.jetbrains.compose.resources.DrawableResource
import smart_home_ui.shared.generated.resources.Res
import smart_home_ui.shared.generated.resources.ic_error

/**
 * Takes the place of a value that the backend could not provide.
 *
 * [description] is what a screen reader says: null when a text next to the warning already says it.
 * [style] is the one of the text it stands with, so that it has the same height.
 * [icon] tells which value is missing, where its place alone does not.
 */
@Composable
internal fun FieldWarning(
    tag: String,
    description: String?,
    style: TextStyle = LocalTextStyle.current,
    icon: DrawableResource = Res.drawable.ic_error,
) {
    TextIcon(
        icon = icon,
        style = style,
        tint = MaterialTheme.colorScheme.error,
        modifier = Modifier.testTag(tag).clearAndSetSemantics {
            if (description != null) contentDescription = description
        }
    )
}
