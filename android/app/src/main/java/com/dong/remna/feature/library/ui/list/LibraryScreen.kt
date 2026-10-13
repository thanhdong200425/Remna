package com.dong.remna.feature.library.ui.list

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dong.remna.R
import com.dong.remna.core.common.LibraryFilter
import com.dong.remna.core.common.LibraryGroup
import com.dong.remna.core.common.LibraryGroupLabel
import com.dong.remna.core.designsystem.components.RemnaChip
import com.dong.remna.core.designsystem.components.RemnaEmptyArt
import com.dong.remna.core.designsystem.components.RemnaEmptyState
import com.dong.remna.core.designsystem.components.RemnaFloatingNavBar
import com.dong.remna.core.designsystem.components.RemnaIcon
import com.dong.remna.core.designsystem.components.RemnaIconName
import com.dong.remna.core.designsystem.components.RemnaListRow
import com.dong.remna.core.designsystem.components.RemnaNavBarClearance
import com.dong.remna.core.designsystem.components.RemnaNavTab
import com.dong.remna.core.designsystem.components.RemnaSectionLabel
import com.dong.remna.core.designsystem.components.RemnaTextButton
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.ui.domainErrorMessage
import com.dong.remna.feature.library.ui.SavedItemPreviews
import com.dong.remna.feature.library.ui.libraryGroupLabel
import com.dong.remna.feature.library.ui.savedItemSubtitle
import com.dong.remna.feature.library.ui.savedItemTitle

/** The chips: All, then one per kind in the order the kinds were added. */
private val FILTERS = listOf(
    LibraryFilter.All to R.string.library_filter_all,
    LibraryFilter.Calendar to R.string.library_filter_events,
    LibraryFilter.Vocabulary to R.string.library_filter_words,
    LibraryFilter.Place to R.string.library_filter_places,
    LibraryFilter.Contact to R.string.library_filter_contacts,
    LibraryFilter.Task to R.string.library_filter_tasks,
    LibraryFilter.Reminder to R.string.library_filter_reminders,
    LibraryFilter.Note to R.string.library_filter_notes,
)

/**
 * The library list. Port of `expo/src/components/library-screen.tsx`.
 *
 * [focusSearch] is Expo's `/library?focus=search`, which Home's magnifier navigates to. It opens
 * the keyboard on the search field once, on the first composition — not on every recomposition, or
 * the keyboard would reappear after the user dismissed it.
 */
@Composable
fun LibraryRoute(
    focusSearch: Boolean,
    onTabClick: (RemnaNavTab) -> Unit,
    onChooseScreenshotClick: () -> Unit,
    onItemClick: (SavedItem) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Not null while the export sheet is open. The text is built once, when the user asks for it.
    var exportText by remember { mutableStateOf<String?>(null) }

    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose {}
    }

    LibraryScreen(
        uiState = uiState,
        focusSearch = focusSearch,
        onQueryChange = viewModel::onQueryChange,
        onFilterChange = viewModel::onFilterChange,
        onRefresh = viewModel::refresh,
        onTabClick = onTabClick,
        onChooseScreenshotClick = onChooseScreenshotClick,
        onItemClick = onItemClick,
        modifier = modifier,
        onExportClick = { exportText = viewModel.exportText() },
    )

    exportText?.let { text ->
        ExportWordsSheet(wordCount = uiState.wordCount, text = text, onDismiss = { exportText = null })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LibraryScreen(
    uiState: LibraryUiState,
    focusSearch: Boolean = false,
    onQueryChange: (String) -> Unit = {},
    onFilterChange: (LibraryFilter) -> Unit = {},
    onRefresh: () -> Unit = {},
    onTabClick: (RemnaNavTab) -> Unit = {},
    onChooseScreenshotClick: () -> Unit = {},
    onItemClick: (SavedItem) -> Unit = {},
    modifier: Modifier = Modifier,
    onExportClick: () -> Unit = {},
) {
    Box(modifier = modifier.fillMaxSize().background(RemnaColors.Background)) {
        PullToRefreshBox(
            isRefreshing = uiState.loading,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .statusBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = RemnaNavBarClearance),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(52.dp)) {
                    Text(
                        text = stringResource(R.string.library_title),
                        style = RemnaTextStyles.AppTitle,
                        color = RemnaColors.Heading,
                        modifier = Modifier.weight(1f),
                    )
                    // Only with a word to export: an event has no place in a word list.
                    if (uiState.wordCount > 0) {
                        RemnaTextButton(label = stringResource(R.string.export_open), onClick = onExportClick)
                    }
                }

                SearchField(
                    query = uiState.query,
                    focusOnOpen = focusSearch,
                    onQueryChange = onQueryChange,
                )

                // The row scrolls sideways: with a chip per kind, the chips do not fit on a
                // narrow phone, and a chip that is cut is worse than one that is off screen.
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    FILTERS.forEach { (filter, label) ->
                        RemnaChip(
                            label = stringResource(label),
                            selected = uiState.filter == filter,
                            onClick = { onFilterChange(filter) },
                        )
                    }
                }

                uiState.error?.let { error ->
                    Text(
                        text = domainErrorMessage(error),
                        style = RemnaTextStyles.DetailSecondary,
                        color = RemnaColors.Error,
                    )
                }

                if (uiState.nothingSaved) {
                    RemnaEmptyState(
                        art = RemnaEmptyArt.Library,
                        title = stringResource(R.string.library_empty_title),
                        body = stringResource(R.string.library_empty_body),
                        modifier = Modifier.padding(top = 48.dp),
                    )
                }

                if (uiState.nothingMatched) {
                    Text(
                        text = stringResource(uiState.noMatchMessage()),
                        style = RemnaTextStyles.Body,
                        color = RemnaColors.Muted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
                    )
                }

                uiState.groups.forEach { group ->
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        RemnaSectionLabel(libraryGroupLabel(group.label))
                        group.items.forEach { item ->
                            RemnaListRow(
                                kind = item.kind,
                                title = savedItemTitle(item),
                                subtitle = savedItemSubtitle(item),
                                onClick = { onItemClick(item) },
                            )
                        }
                    }
                }
            }
        }

        RemnaFloatingNavBar(
            active = RemnaNavTab.Library,
            onTabClick = onTabClick,
            onScanClick = onChooseScreenshotClick,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

/**
 * Which "nothing here" line to show.
 *
 * Expo has a third branch for the `All` filter, but it cannot be reached: with no query and no kind
 * filter, a library that holds anything always produces a group. Searching wins over the kind,
 * because the search is what the user just typed.
 */
private fun LibraryUiState.noMatchMessage(): Int = when {
    query.isNotBlank() -> R.string.library_no_match_search

    // One branch per filter and no `else`: a new filter does not compile until it has its own
    // line. With an `else`, a new filter would say "No words saved yet."
    else -> when (filter) {
        LibraryFilter.Calendar -> R.string.library_no_events

        LibraryFilter.Vocabulary -> R.string.library_no_words

        LibraryFilter.Place -> R.string.library_no_places

        LibraryFilter.Contact -> R.string.library_no_contacts

        LibraryFilter.Task -> R.string.library_no_tasks

        LibraryFilter.Reminder -> R.string.library_no_reminders

        LibraryFilter.Note -> R.string.library_no_notes

        // Not reached: with no query and no kind filter, a library that holds anything shows it.
        LibraryFilter.All -> R.string.library_no_match_search
    }
}

/**
 * A tonal pill with a magnifier and one line of text.
 *
 * `BasicTextField` rather than Material's `TextField`: the Expo field is a bare `TextInput` inside a
 * rounded `View`, and Material's decoration box brings a label slot, an indicator line and its own
 * 56dp height that would all have to be turned off again.
 */
@Composable
private fun SearchField(query: String, focusOnOpen: Boolean, onQueryChange: (String) -> Unit) {
    val label = stringResource(R.string.library_search)
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    if (focusOnOpen) {
        LaunchedEffect(Unit) { focusRequester.requestFocus() }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RemnaRadii.Pill)
            .background(RemnaColors.SurfaceTonal)
            .padding(horizontal = 18.dp),
    ) {
        RemnaIcon(name = RemnaIconName.Search, size = 20.dp, tint = RemnaColors.Muted)

        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(text = label, style = RemnaTextStyles.Body, color = RemnaColors.Muted)
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = RemnaTextStyles.Body.copy(color = RemnaColors.Heading),
                cursorBrush = SolidColor(RemnaColors.Primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .semantics { contentDescription = label },
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun LibraryScreenPreview() {
    RemnaTheme {
        LibraryScreen(
            uiState = LibraryUiState(
                groups = listOf(LibraryGroup(LibraryGroupLabel.ThisWeek, SavedItemPreviews.items)),
                savedCount = SavedItemPreviews.items.size,
            ),
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun LibraryScreenEmptyPreview() {
    RemnaTheme { LibraryScreen(uiState = LibraryUiState()) }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun LibraryScreenNoMatchPreview() {
    RemnaTheme { LibraryScreen(uiState = LibraryUiState(query = "zzz", savedCount = 2)) }
}
