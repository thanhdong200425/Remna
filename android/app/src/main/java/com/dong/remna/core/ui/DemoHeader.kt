package com.dong.remna.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dong.remna.R
import com.dong.remna.core.designsystem.components.RemnaHeaderLeading
import com.dong.remna.core.designsystem.components.RemnaIconButton
import com.dong.remna.core.designsystem.components.RemnaIconName
import com.dong.remna.core.designsystem.components.RemnaTextButton
import com.dong.remna.core.designsystem.components.RemnaTextButtonTone
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.analysis.SampleKind

/**
 * The place of one screen in the onboarding demo: step [number] of [total].
 *
 * The two samples have a different number of screens (user decision, 2026-10-11):
 * - Event: Preview, Draft, share guide. Three steps.
 * - Word: Preview, Choose word, Review word, share guide. Four steps.
 */
data class DemoStep(val number: Int, val total: Int) {
    companion object {
        const val EVENT_TOTAL = 3
        const val WORD_TOTAL = 4

        /**
         * Preview, Review place, share guide. No sample is a place. This is the demo of a sample
         * that the AI reads as a place, which the review screen must still be able to finish.
         */
        const val PLACE_TOTAL = 3

        /** Preview, Review contact, share guide. The same case as [PLACE_TOTAL], for a contact. */
        const val CONTACT_TOTAL = 3

        /** Preview, the review screen of a task, a reminder or a note, share guide. The same case again. */
        const val ITEM_TOTAL = 3

        /** Preview knows only which sample was picked, because nothing is analyzed yet. */
        fun preview(sample: SampleKind) = DemoStep(
            number = 1,
            total = when (sample) {
                SampleKind.Event -> EVENT_TOTAL
                SampleKind.Word -> WORD_TOTAL
            },
        )

        /** The number of steps of the demo that ends with an item of [kind]. */
        fun totalFor(kind: AnalysisKind): Int = when (kind) {
            AnalysisKind.Calendar -> EVENT_TOTAL
            AnalysisKind.Vocabulary -> WORD_TOTAL
            AnalysisKind.Place -> PLACE_TOTAL
            AnalysisKind.Contact -> CONTACT_TOTAL
            AnalysisKind.Task, AnalysisKind.Reminder, AnalysisKind.Note -> ITEM_TOTAL
        }

        val EventDraft = DemoStep(number = 2, total = EVENT_TOTAL)
        val ChooseWord = DemoStep(number = 2, total = WORD_TOTAL)
        val ReviewWord = DemoStep(number = 3, total = WORD_TOTAL)
        val ReviewPlace = DemoStep(number = 2, total = PLACE_TOTAL)
        val ReviewContact = DemoStep(number = 2, total = CONTACT_TOTAL)
        val ReviewItem = DemoStep(number = 2, total = ITEM_TOTAL)

        /** The share guide is the last step of both demos. */
        fun shareGuide(total: Int) = DemoStep(number = total, total = total)
    }
}

/**
 * The header of a screen in the onboarding demo. The user chose this layout on 2026-10-11.
 *
 * - Top row: the round button, a bar with one part per demo step, and Skip.
 * - Under it: a large left-aligned title, the line "Demo · step 1 of 3", and one short sentence.
 *
 * It is for the demo only. In normal use the same screens keep
 * [com.dong.remna.core.designsystem.components.RemnaScreenHeader].
 *
 * @param onSkip leaves the demo. Null on the last step, which has no Skip.
 */
@Composable
fun DemoHeader(
    step: DemoStep,
    title: String,
    help: String,
    leading: RemnaHeaderLeading,
    onLeadingClick: () -> Unit,
    modifier: Modifier = Modifier,
    onSkip: (() -> Unit)? = null,
) {
    Column(modifier = modifier.fillMaxWidth().statusBarsPadding()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(horizontal = 16.dp),
        ) {
            RemnaIconButton(
                icon = if (leading == RemnaHeaderLeading.Close) RemnaIconName.Close else RemnaIconName.Back,
                label = stringResource(
                    if (leading == RemnaHeaderLeading.Close) R.string.header_close else R.string.header_back,
                ),
                onClick = onLeadingClick,
            )
            DemoProgressBar(step = step, modifier = Modifier.weight(1f))
            if (onSkip != null) {
                RemnaTextButton(
                    label = stringResource(R.string.onboarding_skip),
                    onClick = onSkip,
                    tone = RemnaTextButtonTone.Muted,
                )
            } else {
                // Keeps the bar the same length as on a step that has Skip.
                Spacer(Modifier.width(SkipPlaceholderWidth))
            }
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 14.dp),
        ) {
            Text(
                text = title,
                style = RemnaTextStyles.HeroTitle,
                color = RemnaColors.Heading,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(R.string.demo_step, step.number, step.total),
                style = RemnaTextStyles.RowSubtitle.copy(fontWeight = FontWeight.SemiBold),
                color = RemnaColors.PrimaryInk,
            )
            Text(text = help, style = RemnaTextStyles.ItemBody, color = RemnaColors.Muted)
        }
    }
}

/** One part per step. The line under the title says the same thing, so TalkBack skips the bar. */
@Composable
private fun DemoProgressBar(step: DemoStep, modifier: Modifier = Modifier) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = modifier.clearAndSetSemantics {}) {
        repeat(step.total) { index ->
            Box(
                Modifier
                    .weight(1f)
                    .height(5.dp)
                    .clip(RemnaRadii.Pill)
                    .background(if (index < step.number) RemnaColors.Primary else RemnaColors.Outline),
            )
        }
    }
}

private val SkipPlaceholderWidth = 30.dp

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
@Composable
private fun DemoHeaderPreview() {
    RemnaTheme {
        DemoHeader(
            step = DemoStep.preview(SampleKind.Event),
            title = "Review before upload",
            help = "This sample screenshot is made up. Tap Analyze to see what Remnas finds.",
            leading = RemnaHeaderLeading.Close,
            onLeadingClick = {},
            onSkip = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
@Composable
private fun DemoHeaderLastStepPreview() {
    RemnaTheme {
        DemoHeader(
            step = DemoStep.shareGuide(DemoStep.WORD_TOTAL),
            title = "Share from any app",
            help = "Next time, start from the screenshot. You do not need to open Remnas first.",
            leading = RemnaHeaderLeading.Close,
            onLeadingClick = {},
        )
    }
}
