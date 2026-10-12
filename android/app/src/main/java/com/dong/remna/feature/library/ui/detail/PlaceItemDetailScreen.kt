@file:OptIn(ExperimentalTime::class)

package com.dong.remna.feature.library.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dong.remna.R
import com.dong.remna.core.common.CalendarLabels
import com.dong.remna.core.designsystem.components.RemnaButton
import com.dong.remna.core.designsystem.components.RemnaButtonVariant
import com.dong.remna.core.designsystem.components.RemnaCard
import com.dong.remna.core.designsystem.components.RemnaIconName
import com.dong.remna.core.designsystem.components.RemnaIconRow
import com.dong.remna.core.designsystem.components.RemnaTypeBadge
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.handoff.HandOff
import com.dong.remna.core.domain.handoff.handOff
import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.ui.handoff.open
import com.dong.remna.feature.library.ui.SavedItemPreviews
import kotlinx.datetime.TimeZone
import kotlin.time.ExperimentalTime

/** The screen of a saved place. New in step 3. It has the form of the two other item screens. */
@Composable
fun PlaceItemDetailRoute(itemId: String, onBack: () -> Unit, onDeleted: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel: SavedItemDetailViewModel =
        hiltViewModel<SavedItemDetailViewModel, SavedItemDetailViewModel.Factory>(
            creationCallback = { factory -> factory.create(itemId) },
        )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(viewModel) { viewModel.events.collect { onDeleted() } }

    PlaceItemDetailScreen(
        uiState = uiState,
        onBack = onBack,
        onRetry = viewModel::reload,
        onToggleScreenshot = viewModel::toggleScreenshot,
        onDelete = viewModel::delete,
        onHandOff = { handOff -> viewModel.onHandOffResult(opened = context.open(handOff)) },
        modifier = modifier,
    )
}

@Composable
internal fun PlaceItemDetailScreen(
    uiState: SavedItemDetailUiState,
    onBack: () -> Unit = {},
    onRetry: () -> Unit = {},
    onToggleScreenshot: () -> Unit = {},
    onDelete: () -> Unit = {},
    onHandOff: (HandOff) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var confirming by remember { mutableStateOf(false) }
    val place = uiState.item as? SavedItem.Place

    SavedItemDetailScaffold(
        uiState = uiState,
        title = stringResource(R.string.item_place_title),
        loadingLabel = stringResource(R.string.item_place_loading),
        screenshotLabel = stringResource(R.string.item_place_screenshot_label),
        deleteLabel = stringResource(R.string.item_delete_place),
        onBack = onBack,
        onRetry = onRetry,
        onToggleScreenshot = onToggleScreenshot,
        onDeleteClick = { confirming = true },
        modifier = modifier,
        // The same slot the event screen uses for "Open in Android Calendar".
        secondaryAction = {
            RemnaButton(
                label = stringResource(R.string.item_open_in_maps),
                onClick = { place?.handOff()?.let(onHandOff) },
                variant = RemnaButtonVariant.Tonal,
                enabled = !uiState.busy,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        place ?: return@SavedItemDetailScaffold

        // A place with no name has its address as the title. The address is then not repeated
        // in the card.
        val placeName = place.name
        val addressRow = if (placeName != null) place.address else null

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            RemnaTypeBadge(kind = AnalysisKind.Place)
            Text(
                text = placeName ?: place.address.orEmpty(),
                style = RemnaTextStyles.ItemTitle,
                color = RemnaColors.Heading,
            )
        }

        if (addressRow != null || place.note != null) {
            RemnaCard(padding = 16.dp, gap = 0.dp) {
                RemnaIconRow(icon = RemnaIconName.Pin, primary = addressRow, last = place.note == null)
                RemnaIconRow(icon = RemnaIconName.Notes, primary = place.note, last = true)
            }
        }

        Text(
            // The zone of the phone: this is when the user saved the place.
            text = stringResource(
                R.string.item_saved_on,
                CalendarLabels.dateLong(place.createdAt, TimeZone.currentSystemDefault()),
            ),
            style = RemnaTextStyles.ItemFootnote,
            color = RemnaColors.Muted,
        )
    }

    if (confirming) {
        DeleteItemDialog(
            title = stringResource(R.string.item_delete_place_title),
            body = stringResource(R.string.item_delete_place_body),
            onConfirm = {
                confirming = false
                onDelete()
            },
            onDismiss = { confirming = false },
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun PlaceItemDetailPreview() {
    RemnaTheme {
        PlaceItemDetailScreen(uiState = SavedItemDetailUiState(item = SavedItemPreviews.place, loading = false))
    }
}
