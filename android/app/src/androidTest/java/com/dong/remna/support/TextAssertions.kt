package com.dong.remna.support

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Assert.assertTrue
import kotlin.math.ceil

/**
 * Fails when a one-line label is cut: the text needs more width than its node has on screen.
 *
 * `assertIsDisplayed` passes for a button that reads "Save to libr…", because the semantics still
 * carry the whole label. Use this on an unmerged text node.
 *
 * It does not read `hasVisualOverflow` or `isLineEllipsized` from the semantics layout: that layout
 * is measured again with the window's width, not the button's, so it never looks cut.
 */
fun SemanticsNodeInteraction.assertTextNotCut(): SemanticsNodeInteraction {
    val node = fetchSemanticsNode()
    val layouts = mutableListOf<TextLayoutResult>()
    node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
    layouts.forEach { layout ->
        val needed = ceil(layout.multiParagraph.intrinsics.maxIntrinsicWidth).toInt()
        val available = node.size.width
        assertTrue(
            "\"${layout.layoutInput.text}\" needs ${needed}px but has ${available}px",
            needed <= available + 1,
        )
    }
    return this
}
