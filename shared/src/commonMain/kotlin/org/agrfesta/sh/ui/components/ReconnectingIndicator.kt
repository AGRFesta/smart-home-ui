package org.agrfesta.sh.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag

/** The connection of the stream is lost: the values on the screen are the last received ones. */
@Composable
internal fun ReconnectingIndicator() {
    LinearProgressIndicator(modifier = Modifier.fillMaxWidth().testTag("reconnecting_indicator"))
}
