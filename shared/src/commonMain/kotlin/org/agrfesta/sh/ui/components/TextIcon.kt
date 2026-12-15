package org.agrfesta.sh.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/**
 * An icon that stands next to a text: as tall as a line of [style], so it grows with the system font,
 * and in the colour of the text unless [tint] says otherwise.
 *
 * It says nothing to a screen reader: [description] gives it a name, when no text next to it says the same.
 */
@Composable
internal fun TextIcon(
    icon: DrawableResource,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    tint: Color = Color.Unspecified,
    description: String? = null,
) {
    val fontSize = style.fontSize.orDefault()
    val lineHeight: TextUnit = when {
        style.lineHeight.isEm -> (fontSize.value * style.lineHeight.value).sp
        style.lineHeight.isSpecified -> style.lineHeight
        else -> fontSize
    }
    Icon(
        painter = painterResource(icon),
        contentDescription = description,
        tint = tint.takeOrElse { style.color.takeOrElse { LocalContentColor.current } },
        modifier = modifier.size(with(LocalDensity.current) { lineHeight.toDp() })
    )
}

private fun TextUnit.orDefault() = if (isSpecified) this else 16.sp
