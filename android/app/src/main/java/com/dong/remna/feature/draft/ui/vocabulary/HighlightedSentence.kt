package com.dong.remna.feature.draft.ui.vocabulary

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dong.remna.core.common.SentenceSegment
import com.dong.remna.core.common.segmentSentence
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.vocabulary.CandidateOrigin
import com.dong.remna.core.domain.vocabulary.VocabularyCandidate
import com.dong.remna.core.domain.vocabulary.VocabularyCard

/**
 * The source sentence with every candidate tappable where it appears. Port of the inline highlight
 * in `expo/src/components/word-choice-screen.tsx`.
 *
 * Built as a [FlowRow] of word tokens rather than one `Text` with `LinkAnnotation` spans, for two
 * reasons. Each candidate becomes a real, separately labelled tap target, which a text span is not —
 * TalkBack reads it and a test can find it by name. And the tinted word gets its own padding, which
 * is what the Expo version fakes by padding the highlight with literal spaces.
 *
 * Plain text keeps its trailing space inside its own token, so the row wraps between words and
 * punctuation still sits tight against the word before it.
 */
@Composable
fun HighlightedSentence(
    segments: List<SentenceSegment>,
    selectedTerm: String?,
    onChoose: (VocabularyCandidate) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(0.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier,
    ) {
        segments.forEach { segment ->
            when (segment) {
                is SentenceSegment.Text -> segment.value.tokenize().forEach { token ->
                    Text(text = token, style = SentenceStyle, color = RemnaColors.Heading)
                }

                is SentenceSegment.Candidate -> CandidateWord(
                    segment = segment,
                    selected = segment.candidate.card.term == selectedTerm,
                    onChoose = onChoose,
                )
            }
        }
    }
}

@Composable
private fun CandidateWord(
    segment: SentenceSegment.Candidate,
    selected: Boolean,
    onChoose: (VocabularyCandidate) -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(HighlightShape)
            .background(if (selected) RemnaColors.SuccessSoft else RemnaColors.WarningSoft)
            .clickable(role = Role.Button) { onChoose(segment.candidate) }
            .semantics {
                // The dictionary term, not the surface form: that is what the user is choosing, and
                // it is what the chips and the review card show.
                contentDescription = segment.candidate.card.term
                this.selected = selected
            }
            .padding(horizontal = 6.dp, vertical = 3.dp),
    ) {
        Text(
            text = segment.value,
            style = SentenceStyle.copy(fontWeight = FontWeight.Bold),
            color = if (selected) RemnaColors.Success else HighlightInk,
        )
    }
}

/** Each word keeps the whitespace that follows it, so the row wraps between words and not inside. */
private fun String.tokenize(): List<String> = split(TOKEN_BOUNDARY).filter { it.isNotEmpty() }

private val TOKEN_BOUNDARY = Regex("(?<=\\s)")

private val SentenceStyle = RemnaTextStyles.Body.copy(fontSize = 17.sp, lineHeight = 30.sp)

/** 6dp, so a tinted word reads as one shape without turning into a chip. */
private val HighlightShape = RoundedCornerShape(6.dp)

/**
 * The unselected highlight's ink. An inline literal in `word-choice-screen.tsx`, not a token in
 * `theme.ts`, so it stays here rather than inventing a name in `RemnaColors`.
 */
private val HighlightInk = Color(0xFF6B4E00)

@Preview(showBackground = true, backgroundColor = 0xFFFFFFFF, widthDp = 330)
@Composable
private fun HighlightedSentencePreview() {
    val candidates = listOf(
        VocabularyCandidate(
            card = VocabularyCard(term = "proposal", definition = "A plan put forward."),
            surfaceForm = "proposal",
            origin = CandidateOrigin.Detected,
        ),
        VocabularyCandidate(
            card = VocabularyCard(term = "skepticism", definition = "A doubting attitude."),
            surfaceForm = "skepticism",
            origin = CandidateOrigin.Detected,
        ),
    )
    RemnaTheme {
        HighlightedSentence(
            segments = segmentSentence(
                "The proposal was met with considerable skepticism by the board.",
                candidates,
            ).segments,
            selectedTerm = "skepticism",
            onChoose = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}
