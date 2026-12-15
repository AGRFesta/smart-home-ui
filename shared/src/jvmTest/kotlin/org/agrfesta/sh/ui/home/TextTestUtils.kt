package org.agrfesta.sh.ui.home

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.text.TextLayoutResult

/** The layout of the text of this node, as it is drawn. */
fun SemanticsNodeInteraction.textLayout(): TextLayoutResult {
    val results = mutableListOf<TextLayoutResult>()
    fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
    return results.single()
}

/** The colour the text of this node is drawn in. */
fun SemanticsNodeInteraction.textColor(): Color = textLayout().layoutInput.style.color
