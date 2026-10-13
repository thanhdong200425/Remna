package com.dong.remna.feature.library.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dong.remna.R
import com.dong.remna.core.common.CalendarLabels
import com.dong.remna.core.common.LibraryFilter
import com.dong.remna.core.common.UpcomingDay
import com.dong.remna.core.common.UpcomingItem
import com.dong.remna.core.designsystem.components.RemnaButton
import com.dong.remna.core.designsystem.components.RemnaButtonVariant
import com.dong.remna.core.designsystem.components.RemnaFloatingNavBar
import com.dong.remna.core.designsystem.components.RemnaIconButton
import com.dong.remna.core.designsystem.components.RemnaIconName
import com.dong.remna.core.designsystem.components.RemnaListRow
import com.dong.remna.core.designsystem.components.RemnaNavBarClearance
import com.dong.remna.core.designsystem.components.RemnaNavTab
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaControlHeight
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.analysis.ResumePoint
import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.domain.onboarding.ChecklistStep
import com.dong.remna.core.ui.domainErrorMessage
import com.dong.remna.feature.library.ui.SavedItemPreviews
import com.dong.remna.feature.library.ui.savedItemSubtitle
import com.dong.remna.feature.library.ui.savedItemTitle
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

/**
 * Home, wired to its ViewModel. It started as a port of `expo/src/components/home-screen.tsx`.
 * Since 2026-10-13 the sections are its own: see "Home" in `android/PLAN.md`.
 *
 * The list refreshes whenever the screen comes back into view, which is what Expo's
 * `useFocusEffect` does. `LifecycleResumeEffect` is the Compose equivalent that also fires when the
 * app returns from the background — deleting an item in the calendar app and coming back should not
 * leave a stale row here.
 */
@Composable
fun HomeRoute(
    onSearchClick: () -> Unit,
    onTabClick: (RemnaNavTab) -> Unit,
    onChooseScreenshotClick: () -> Unit,
    onResumeClick: (ResumePoint) -> Unit,
    onItemClick: (SavedItem) -> Unit,
    onFilterClick: (LibraryFilter) -> Unit,
    onChecklistStepClick: (ChecklistStep) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose {}
    }

    HomeScreen(
        uiState = uiState,
        onSearchClick = onSearchClick,
        onTabClick = onTabClick,
        onChooseScreenshotClick = onChooseScreenshotClick,
        onResumeClick = { onResumeClick(uiState.resumePoint) },
        onItemClick = onItemClick,
        onRefresh = viewModel::refresh,
        onFilterClick = onFilterClick,
        onChecklistStepClick = onChecklistStepClick,
        onHideChecklist = viewModel::hideChecklist,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeScreen(
    uiState: HomeUiState,
    onSearchClick: () -> Unit,
    onTabClick: (RemnaNavTab) -> Unit,
    onChooseScreenshotClick: () -> Unit,
    onResumeClick: () -> Unit,
    onItemClick: (SavedItem) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    onFilterClick: (LibraryFilter) -> Unit = {},
    onChecklistStepClick: (ChecklistStep) -> Unit = {},
    onHideChecklist: () -> Unit = {},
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    Text(
                        text = stringResource(R.string.home_title),
                        style = RemnaTextStyles.AppTitle,
                        color = RemnaColors.Heading,
                    )
                    RemnaIconButton(
                        icon = RemnaIconName.Search,
                        label = stringResource(R.string.home_search_label),
                        onClick = onSearchClick,
                    )
                }

                uiState.checklist?.let { done ->
                    HomeChecklistCard(done = done, onStepClick = onChecklistStepClick, onHide = onHideChecklist)
                }

                HeroCard(
                    canResumeDraft = uiState.canResumeDraft,
                    onChooseScreenshotClick = onChooseScreenshotClick,
                    onResumeClick = onResumeClick,
                )

                // A failed refresh keeps the rows below and explains itself here, rather than
                // replacing a list the user can still read with an error screen.
                uiState.error?.let { error ->
                    Text(
                        text = domainErrorMessage(error),
                        style = RemnaTextStyles.DetailSecondary,
                        color = RemnaColors.Error,
                    )
                }

                // One of the two, or neither. "Up next" wins: a time that is still to come says
                // more than the order of saving. With nothing saved, neither shows, and no
                // placeholder takes the place.
                if (uiState.upNext.isNotEmpty()) {
                    HomeSection(title = stringResource(R.string.home_up_next)) {
                        uiState.upNext.forEach { upcoming ->
                            RemnaListRow(
                                kind = upcoming.item.kind,
                                title = savedItemTitle(upcoming.item),
                                subtitle = upNextSubtitle(upcoming),
                                onClick = { onItemClick(upcoming.item) },
                            )
                        }
                    }
                } else if (uiState.showRecent) {
                    HomeSection(title = stringResource(R.string.home_recently_saved)) {
                        uiState.recent.forEach { item ->
                            RemnaListRow(
                                kind = item.kind,
                                title = savedItemTitle(item),
                                subtitle = savedItemSubtitle(item),
                                onClick = { onItemClick(item) },
                            )
                        }
                    }
                }

                HomeSection(title = stringResource(R.string.library_title)) {
                    HomeLibraryGrid(count = uiState::count, onFilterClick = onFilterClick)
                }
            }
        }

        RemnaFloatingNavBar(
            active = RemnaNavTab.Home,
            onTabClick = onTabClick,
            onScanClick = onChooseScreenshotClick,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

/**
 * The screenshot card: one sentence and one action, plus Resume draft while a flow waits.
 *
 * Until 2026-10-13 it also had a "SCREENSHOTS" eyebrow, the seven kinds in its headline and a
 * second line. The intro pages say all of that just before the user gets here, and the kinds are
 * the Library tiles below now.
 */
@Composable
private fun HeroCard(canResumeDraft: Boolean, onChooseScreenshotClick: () -> Unit, onResumeClick: () -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RemnaRadii.HeroShape)
            .background(RemnaColors.PrimarySoft)
            .padding(20.dp),
    ) {
        Text(
            text = stringResource(R.string.home_hero_title),
            style = RemnaTextStyles.HomeCardTitle,
            color = RemnaColors.OnPrimarySoft,
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            RemnaButton(
                label = stringResource(R.string.home_choose_screenshot),
                onClick = onChooseScreenshotClick,
                modifier = Modifier.fillMaxWidth(),
            )
            if (canResumeDraft) {
                RemnaButton(
                    label = stringResource(R.string.home_resume_draft),
                    onClick = onResumeClick,
                    variant = RemnaButtonVariant.Outlined,
                    height = RemnaControlHeight.Secondary,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** One section of Home: its heading, then its rows or its tiles. */
@Composable
private fun HomeSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(top = 8.dp),
    ) {
        Text(
            text = title,
            style = RemnaTextStyles.SectionHeading,
            color = RemnaColors.Heading,
            modifier = Modifier.semantics { heading() },
        )
        content()
    }
}

/**
 * The second line of an "Up next" row: "Today · 7:00 PM", "Tomorrow", or the date the library
 * shows for a day that is farther away. The time is the wall-clock time in the zone of the item.
 */
@Composable
private fun upNextSubtitle(upcoming: UpcomingItem): String {
    val day = when (upcoming.day) {
        UpcomingDay.Today -> stringResource(R.string.home_today)
        UpcomingDay.Tomorrow -> stringResource(R.string.home_tomorrow)
        UpcomingDay.Later -> return savedItemSubtitle(upcoming.item)
    }
    // A task with only a due date has no time to show.
    val time = upcoming.time ?: return day
    return stringResource(R.string.home_day_and_time, day, CalendarLabels.localTime(time))
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun HomeScreenPreview() {
    RemnaTheme { HomeScreen(uiState = HomeUiState()) }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun HomeScreenResumablePreview() {
    RemnaTheme { HomeScreen(uiState = HomeUiState(resumePoint = ResumePoint.Draft)) }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 900)
@Composable
private fun HomeScreenChecklistPreview() {
    RemnaTheme { HomeScreen(uiState = HomeUiState(checklist = setOf(ChecklistStep.TrySample))) }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun HomeScreenUpNextPreview() {
    RemnaTheme {
        HomeScreen(
            uiState = HomeUiState(
                upNext = listOf(
                    UpcomingItem(SavedItemPreviews.event, LocalDate(2026, 9, 8), LocalTime(9, 0), UpcomingDay.Today),
                    UpcomingItem(SavedItemPreviews.task, LocalDate(2026, 9, 9), null, UpcomingDay.Tomorrow),
                ),
                recent = SavedItemPreviews.items,
                savedCount = 3,
                countByKind = mapOf(AnalysisKind.Calendar to 1, AnalysisKind.Vocabulary to 1, AnalysisKind.Task to 1),
            ),
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun HomeScreenRecentlySavedPreview() {
    RemnaTheme {
        HomeScreen(
            uiState = HomeUiState(
                recent = listOf(SavedItemPreviews.word, SavedItemPreviews.place),
                savedCount = 2,
                countByKind = mapOf(AnalysisKind.Vocabulary to 1, AnalysisKind.Place to 1),
            ),
        )
    }
}

/** The three-argument overload every preview uses, so each one stays a single line. */
@Composable
private fun HomeScreen(uiState: HomeUiState) {
    HomeScreen(
        uiState = uiState,
        onSearchClick = {},
        onTabClick = {},
        onChooseScreenshotClick = {},
        onResumeClick = {},
        onItemClick = {},
        onRefresh = {},
    )
}
