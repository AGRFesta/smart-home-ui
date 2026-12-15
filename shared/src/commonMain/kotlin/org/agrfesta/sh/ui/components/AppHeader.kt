package org.agrfesta.sh.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.painterResource
import smart_home_ui.shared.generated.resources.Res
import smart_home_ui.shared.generated.resources.pikesta_name_logo

@Composable
fun AppHeader(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(Res.drawable.pikesta_name_logo),
        contentDescription = "Pikesta",
        contentScale = ContentScale.Fit,
        alignment = Alignment.CenterStart,
        // The drawing is black on a transparent background: it takes the colour of the text of the theme.
        colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurface),
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .testTag("app_header_logo")
    )
}
