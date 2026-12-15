package org.agrfesta.sh.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlin.test.Test
import smart_home_ui.shared.generated.resources.Res
import smart_home_ui.shared.generated.resources.ic_water_drop

@OptIn(ExperimentalTestApi::class)
class TextIconTest {

    @Test
    fun `should be as tall as a line of a style whose line height is relative to the font size`() =
        runComposeUiTest {
            // Given
            val style = TextStyle(fontSize = 16.sp, lineHeight = 1.5.em)

            // When
            setContent { TextIcon(icon = Res.drawable.ic_water_drop, style = style, modifier = Modifier.testTag("icon")) }

            // Then
            onNodeWithTag("icon", useUnmergedTree = true).assertHeightIsEqualTo(24.dp)
        }
}
