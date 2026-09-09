package com.dong.remna.feature.library.ui.home

import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dong.remna.R
import com.dong.remna.core.designsystem.components.RemnaButton
import com.dong.remna.core.designsystem.components.RemnaButtonVariant
import com.dong.remna.core.designsystem.components.RemnaFloatingNavBar
import com.dong.remna.core.designsystem.components.RemnaIcon
import com.dong.remna.core.designsystem.components.RemnaIconButton
import com.dong.remna.core.designsystem.components.RemnaIconName
import com.dong.remna.core.designsystem.components.RemnaNavBarClearance
import com.dong.remna.core.designsystem.components.RemnaNavTab
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaControlHeight
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.analysis.ResumePoint

/**
 * Home, wired to its ViewModel. Port of `expo/src/components/home-screen.tsx`.
 *
 * **Incomplete on purpose.** Three things the Expo screen has are missing because the data behind
 * them does not exist yet: the "Recent" list and its pull-to-refresh (M3, `GET calendar-items` /
 * `GET vocabulary-items`) and the error line under the hero. Both are slots on this layout, not a
 * redesign of it — the empty card below "Recent" is the state the Expo screen shows when the list
 * comes back empty.
 */
@Composable
fun HomeRoute(
    onSearchClick: () -> Unit,
    onLibraryClick: () -> Unit,
    onChooseScreenshotClick: () -> Unit,
    onResumeClick: (ResumePoint) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    HomeScreen(
        uiState = uiState,
        onSearchClick = onSearchClick,
        onLibraryClick = onLibraryClick,
        onChooseScreenshotClick = onChooseScreenshotClick,
        onResumeClick = { onResumeClick(uiState.resumePoint) },
        modifier = modifier,
    )
}

@Composable
internal fun HomeScreen(
    uiState: HomeUiState,
    onSearchClick: () -> Unit,
    onLibraryClick: () -> Unit,
    onChooseScreenshotClick: () -> Unit,
    onResumeClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize().background(RemnaColors.Background)) {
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

            HeroCard(
                canResumeDraft = uiState.canResumeDraft,
                onChooseScreenshotClick = onChooseScreenshotClick,
                onResumeClick = onResumeClick,
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(top = 8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.home_recent),
                        style = RemnaTextStyles.SectionHeading,
                        color = RemnaColors.Heading,
                    )
                    Text(
                        text = stringResource(R.string.home_see_all),
                        style = RemnaTextStyles.SectionAction,
                        color = RemnaColors.Primary,
                        modifier = Modifier.padding(vertical = 13.dp),
                    )
                }
                RecentEmptyCard()
            }
        }

        RemnaFloatingNavBar(
            active = RemnaNavTab.Home,
            // Home is already the destination showing, so its own tab does nothing.
            onHomeClick = {},
            // The Expo nav bar switches tabs with `router.replace`, so Home and Library never
            // stack. Here it pushes, because a two-entry tab host is a decision that belongs with
            // the Library screen itself (M3) rather than to a stub.
            onLibraryClick = onLibraryClick,
            onScanClick = onChooseScreenshotClick,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
private fun HeroCard(canResumeDraft: Boolean, onChooseScreenshotClick: () -> Unit, onResumeClick: () -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RemnaRadii.HeroShape)
            .background(RemnaColors.PrimarySoft)
            .padding(22.dp),
    ) {
        Text(
            text = stringResource(R.string.home_hero_eyebrow),
            style = RemnaTextStyles.HeroEyebrow,
            color = RemnaColors.Primary,
        )
        Text(
            text = stringResource(R.string.home_hero_title),
            style = RemnaTextStyles.HeroTitle,
            color = RemnaColors.OnPrimarySoft,
        )
        Text(
            text = stringResource(R.string.home_hero_body),
            style = RemnaTextStyles.HeroBody,
            color = RemnaColors.OnPrimarySoftMuted,
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(top = 2.dp),
        ) {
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

/** What the Expo screen shows in place of the list when nothing has been saved yet. */
@Composable
private fun RecentEmptyCard() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RemnaRadii.CardShape)
            .background(RemnaColors.Card)
            .padding(18.dp),
    ) {
        RemnaIcon(name = RemnaIconName.Sparkle, size = 22.dp, tint = RemnaColors.IconMuted)
        Text(
            text = stringResource(R.string.home_empty),
            style = RemnaTextStyles.Body,
            color = RemnaColors.Muted,
            modifier = Modifier.weight(1f),
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun HomeScreenPreview() {
    RemnaTheme {
        HomeScreen(
            uiState = HomeUiState(),
            onSearchClick = {},
            onLibraryClick = {},
            onChooseScreenshotClick = {},
            onResumeClick = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun HomeScreenResumablePreview() {
    RemnaTheme {
        HomeScreen(
            uiState = HomeUiState(resumePoint = ResumePoint.Draft),
            onSearchClick = {},
            onLibraryClick = {},
            onChooseScreenshotClick = {},
            onResumeClick = {},
        )
    }
}
