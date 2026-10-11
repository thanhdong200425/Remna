package com.dong.remna.support

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.dong.remna.core.designsystem.components.RemnaButton
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test

/** The check behind every "the label fits" test must fail when a label really is cut. */
class TextAssertionsTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun aLabelThatFitsPasses() {
        compose.setRemnaContent { Box { RemnaButton(label = "Save to library", onClick = {}) } }

        compose.onNodeWithText("Save to library", useUnmergedTree = true).assertTextNotCut()
    }

    /**
     * Inside a Box: the root of a test is given exact constraints, which would stretch the button to
     * the whole window and ignore its width.
     */
    @Test
    fun aLabelInATooNarrowButtonFails() {
        compose.setRemnaContent {
            Box { RemnaButton(label = "Save to library", onClick = {}, modifier = Modifier.width(90.dp)) }
        }

        assertThrows(AssertionError::class.java) {
            compose.onNodeWithText("Save to library", useUnmergedTree = true).assertTextNotCut()
        }
    }
}
