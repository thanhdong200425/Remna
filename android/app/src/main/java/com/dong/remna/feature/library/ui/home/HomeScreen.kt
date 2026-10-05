package com.dong.remna.feature.library.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dong.remna.R
import com.dong.remna.core.designsystem.components.RemnaButton
import com.dong.remna.core.designsystem.components.RemnaButtonVariant
import com.dong.remna.core.designsystem.components.RemnaFloatingNavBar
import com.dong.remna.core.designsystem.components.RemnaIcon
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
import com.dong.remna.core.domain.analysis.ResumePoint
import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.ui.domainErrorMessage
import com.dong.remna.feature.library.ui.SavedItemPreviews
import com.dong.remna.feature.library.ui.savedItemSubtitle
import com.dong.remna.feature.library.ui.savedItemTitle

/**
 * Home, wired to its ViewModel. Port of `expo/src/components/home-screen.tsx`.
 *
 * The list refreshes whenever the screen comes back into view, which is what Expo's
 * `useFocusEffect` does. `LifecycleResumeEffect` is the Compose equivalent that also fires when the
 * app returns from the background — deleting an item in the calendar app and coming back should not
 * leave a stale row here.
 */
@Composable
fun HomeRoute(
    onSearchClick: () -> Unit,
    onLibraryClick: () -> Unit,
    onChooseScreenshotClick: () -> Unit,
    onResumeClick: (ResumePoint) -> Unit,
    onItemClick: (SavedItem) -> Unit,
    onSignIn: () -> Unit,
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
        onLibraryClick = onLibraryClick,
        onChooseScreenshotClick = onChooseScreenshotClick,
        onResumeClick = { onResumeClick(uiState.resumePoint) },
        onItemClick = onItemClick,
        onRefresh = viewModel::refresh,
        onSignIn = onSignIn,
        onSignOut = viewModel::signOut,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeScreen(
    uiState: HomeUiState,
    onSearchClick: () -> Unit,
    onLibraryClick: () -> Unit,
    onChooseScreenshotClick: () -> Unit,
    onResumeClick: () -> Unit,
    onItemClick: (SavedItem) -> Unit,
    onRefresh: () -> Unit,
    onSignIn: () -> Unit = {},
    onSignOut: () -> Unit = {},
    modifier: Modifier = Modifier,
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

                if (uiState.authReady) {
                    AccountRow(
                        email = uiState.signedInEmail,
                        onSignIn = onSignIn,
                        onSignOut = onSignOut,
                    )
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
                            modifier = Modifier
                                .clickable(onClick = onLibraryClick)
                                .padding(vertical = 13.dp),
                        )
                    }

                    if (uiState.showEmptyCard) RecentEmptyCard()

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
        }

        RemnaFloatingNavBar(
            active = RemnaNavTab.Home,
            // Home is already the destination showing, so its own tab does nothing.
            onHomeClick = {},
            onLibraryClick = onLibraryClick,
            onScanClick = onChooseScreenshotClick,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

/** Signed out: a Sign in action. Signed in: the email and Sign out. Hidden until [HomeUiState.authReady]. */
@Composable
private fun AccountRow(email: String?, onSignIn: () -> Unit, onSignOut: () -> Unit) {
    if (email == null) {
        Text(
            text = stringResource(R.string.home_sign_in),
            style = RemnaTextStyles.SectionAction,
            color = RemnaColors.Primary,
            modifier = Modifier.clickable(onClick = onSignIn).padding(vertical = 4.dp),
        )
    } else {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = email,
                style = RemnaTextStyles.DetailSecondary,
                color = RemnaColors.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.home_sign_out),
                style = RemnaTextStyles.SectionAction,
                color = RemnaColors.Primary,
                modifier = Modifier.clickable(onClick = onSignOut).padding(vertical = 4.dp),
            )
        }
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
    RemnaTheme { HomeScreen(uiState = HomeUiState()) }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun HomeScreenResumablePreview() {
    RemnaTheme { HomeScreen(uiState = HomeUiState(resumePoint = ResumePoint.Draft)) }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun HomeScreenWithItemsPreview() {
    RemnaTheme { HomeScreen(uiState = HomeUiState(recent = SavedItemPreviews.items)) }
}

/** The three-argument overload every preview uses, so each one stays a single line. */
@Composable
private fun HomeScreen(uiState: HomeUiState) {
    HomeScreen(
        uiState = uiState,
        onSearchClick = {},
        onLibraryClick = {},
        onChooseScreenshotClick = {},
        onResumeClick = {},
        onItemClick = {},
        onRefresh = {},
        onSignIn = {},
        onSignOut = {},
    )
}
