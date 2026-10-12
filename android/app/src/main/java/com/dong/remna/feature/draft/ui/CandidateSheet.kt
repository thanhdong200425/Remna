package com.dong.remna.feature.draft.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme

/** One thing the draft found, in two lines. [subtitle] is null when there is no second line. */
data class CandidateRow(val title: String, val subtitle: String?)

/**
 * Every place, or every contact, of a draft. The user taps one to see it on the review screen.
 *
 * A sheet and not a screen of its own: the draft already holds every candidate, so there is
 * nothing to load and no step to come back to. It has the form of the "More" sheet of the kind
 * chips. It knows no kind, so the place screen and the contact screen both use it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CandidateSheet(
    title: String,
    rows: List<CandidateRow>,
    selected: Int,
    onChoose: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = RemnaColors.Background) {
        CandidateList(title = title, rows = rows, selected = selected, onChoose = onChoose)
    }
}

/** The content of the sheet, on its own so a test and a preview can show it without a sheet. */
@Composable
internal fun CandidateList(
    title: String,
    rows: List<CandidateRow>,
    selected: Int,
    onChoose: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 16.dp)
            .navigationBarsPadding(),
    ) {
        Text(
            text = title,
            style = RemnaTextStyles.ScreenTitle,
            color = RemnaColors.Heading,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        rows.forEachIndexed { index, row ->
            val isSelected = index == selected
            Column(
                verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable(role = Role.RadioButton) { onChoose(index) }
                    // One node for the row, so a screen reader says the two lines together.
                    .semantics(mergeDescendants = true) { this.selected = isSelected }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = row.title,
                    style = RemnaTextStyles.FieldValue,
                    color = if (isSelected) RemnaColors.PrimaryInk else RemnaColors.Heading,
                )
                row.subtitle?.let { subtitle ->
                    Text(text = subtitle, style = RemnaTextStyles.RowSubtitle, color = RemnaColors.Muted)
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
@Composable
private fun CandidateListPreview() {
    RemnaTheme {
        CandidateList(
            title = "Places in this screenshot",
            rows = listOf(
                CandidateRow("Sao Mai Noodles", "13 Lo Duc"),
                CandidateRow("Green Bowl", "24 Le Van Huu"),
                CandidateRow("27 Nguyen Trai Street", null),
            ),
            selected = 1,
            onChoose = {},
        )
    }
}
