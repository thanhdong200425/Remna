@file:OptIn(ExperimentalTime::class)

package com.dong.remna.feature.library.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dong.remna.R
import com.dong.remna.core.common.CalendarLabels
import com.dong.remna.core.designsystem.components.RemnaCard
import com.dong.remna.core.designsystem.components.RemnaLabeledBlock
import com.dong.remna.core.designsystem.components.RemnaSectionLabel
import com.dong.remna.core.designsystem.components.RemnaTypeBadge
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.ui.anki.AnkiViewModel
import com.dong.remna.core.ui.anki.SendToAnki
import com.dong.remna.core.ui.partOfSpeechLabel
import com.dong.remna.feature.library.ui.SavedItemPreviews
import kotlinx.datetime.TimeZone
import kotlin.time.ExperimentalTime

/** Port of `expo/src/components/vocabulary-item-detail-screen.tsx`. */
@Composable
fun VocabularyItemDetailRoute(
    itemId: String,
    onBack: () -> Unit,
    onDeleted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: SavedItemDetailViewModel =
        hiltViewModel<SavedItemDetailViewModel, SavedItemDetailViewModel.Factory>(
            creationCallback = { factory -> factory.create(itemId) },
        )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // A second ViewModel, so the item ViewModel stays the same for both kinds. It gets the word
    // once the word is loaded, and it sends a word that was saved a moment ago with the switch on.
    val ankiViewModel: AnkiViewModel = hiltViewModel()
    val word = uiState.item as? SavedItem.Word

    LaunchedEffect(viewModel) { viewModel.events.collect { onDeleted() } }
    LaunchedEffect(word?.id) { word?.let(ankiViewModel::onWordLoaded) }

    VocabularyItemDetailScreen(
        uiState = uiState,
        onBack = onBack,
        onRetry = viewModel::reload,
        onToggleScreenshot = viewModel::toggleScreenshot,
        onDelete = viewModel::delete,
        modifier = modifier,
        ankiAction = { SendToAnki(viewModel = ankiViewModel) },
    )
}

@Composable
internal fun VocabularyItemDetailScreen(
    uiState: SavedItemDetailUiState,
    onBack: () -> Unit = {},
    onRetry: () -> Unit = {},
    onToggleScreenshot: () -> Unit = {},
    onDelete: () -> Unit = {},
    modifier: Modifier = Modifier,
    ankiAction: @Composable () -> Unit = {},
) {
    var confirming by remember { mutableStateOf(false) }
    val word = uiState.item as? SavedItem.Word

    SavedItemDetailScaffold(
        uiState = uiState,
        title = stringResource(R.string.item_word_title),
        loadingLabel = stringResource(R.string.item_word_loading),
        screenshotLabel = stringResource(R.string.item_word_screenshot_label),
        deleteLabel = stringResource(R.string.item_delete_word),
        onBack = onBack,
        onRetry = onRetry,
        onToggleScreenshot = onToggleScreenshot,
        onDeleteClick = { confirming = true },
        modifier = modifier,
        // The same slot the event screen uses for "Open in Android Calendar".
        secondaryAction = ankiAction,
    ) {
        word ?: return@SavedItemDetailScaffold

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            RemnaTypeBadge(kind = AnalysisKind.Vocabulary)
            Text(text = word.term, style = RemnaTextStyles.TermTitle, color = RemnaColors.Heading)

            val subtitle = listOfNotNull(word.pronunciation, word.partOfSpeech?.let { partOfSpeechLabel(it) })
                .joinToString(" · ")
            if (subtitle.isNotEmpty()) {
                Text(text = subtitle, style = RemnaTextStyles.Body, color = RemnaColors.Muted)
            }
        }

        RemnaCard(padding = 18.dp, gap = 16.dp) {
            RemnaLabeledBlock(
                label = stringResource(R.string.item_definition),
                value = word.definition,
                size = 18.sp,
            )
            Divider()
            RemnaLabeledBlock(
                label = stringResource(R.string.item_example),
                value = word.example,
                italic = true,
            )
        }

        word.sourceSentence?.let { sentence ->
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(RemnaColors.SurfaceTonal)
                    .padding(16.dp),
            ) {
                RemnaSectionLabel(stringResource(R.string.item_source_sentence))
                Text(text = sentence, style = RemnaTextStyles.ItemBody, color = RemnaColors.Body)
            }
        }

        Text(
            // The device's own zone here, not an event's: this is when the user saved it.
            text = stringResource(
                R.string.item_saved_on,
                CalendarLabels.dateLong(word.createdAt, TimeZone.currentSystemDefault()),
            ),
            style = RemnaTextStyles.ItemFootnote,
            color = RemnaColors.Muted,
        )
    }

    if (confirming) {
        DeleteItemDialog(
            title = stringResource(R.string.item_delete_word_title),
            body = stringResource(R.string.item_delete_word_body),
            onConfirm = {
                confirming = false
                onDelete()
            },
            onDismiss = { confirming = false },
        )
    }
}

@Composable
private fun Divider() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(RemnaColors.Divider),
    ) {}
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun VocabularyItemDetailPreview() {
    RemnaTheme {
        VocabularyItemDetailScreen(
            uiState = SavedItemDetailUiState(item = SavedItemPreviews.word, loading = false),
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 300)
@Composable
private fun VocabularyItemDetailLoadingPreview() {
    RemnaTheme { VocabularyItemDetailScreen(uiState = SavedItemDetailUiState()) }
}
