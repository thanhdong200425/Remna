package com.dong.remna.core.ui.anki

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dong.remna.R
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.anki.AnkiDeck

/**
 * The decks of AnkiDroid, to pick the one new cards go to. Remnas remembers the choice.
 *
 * Same form as the "More" sheet of the kind chips. Only decks that exist are listed: AnkiDroid
 * always has "Default", and a user who wants another deck creates it in Anki.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AnkiDeckSheet(
    decks: List<AnkiDeck>,
    selected: AnkiDeck?,
    onDeckPicked: (AnkiDeck) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = RemnaColors.Background) {
        AnkiDeckList(decks = decks, selected = selected, onDeckPicked = onDeckPicked)
    }
}

/** The content of the sheet, on its own so a test and a preview can show it without a sheet. */
@Composable
internal fun AnkiDeckList(
    decks: List<AnkiDeck>,
    selected: AnkiDeck?,
    onDeckPicked: (AnkiDeck) -> Unit,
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
            text = stringResource(R.string.anki_deck_sheet_title),
            style = RemnaTextStyles.ScreenTitle,
            color = RemnaColors.Heading,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        decks.forEach { deck ->
            val isSelected = deck.id == selected?.id
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clickable(role = Role.RadioButton) { onDeckPicked(deck) }
                    .semantics { this.selected = isSelected }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = deck.name,
                    style = RemnaTextStyles.FieldValue,
                    color = if (isSelected) RemnaColors.PrimaryInk else RemnaColors.Heading,
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
@Composable
private fun AnkiDeckListPreview() {
    RemnaTheme {
        AnkiDeckList(
            decks = listOf(AnkiDeck(1, "Default"), AnkiDeck(2, "English"), AnkiDeck(3, "English::Travel")),
            selected = AnkiDeck(2, "English"),
            onDeckPicked = {},
        )
    }
}
