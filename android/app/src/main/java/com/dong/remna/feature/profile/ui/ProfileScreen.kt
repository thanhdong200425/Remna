@file:OptIn(ExperimentalTime::class)

package com.dong.remna.feature.profile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dong.remna.R
import com.dong.remna.core.designsystem.components.RemnaButton
import com.dong.remna.core.designsystem.components.RemnaCard
import com.dong.remna.core.designsystem.components.RemnaNavBarClearance
import com.dong.remna.core.designsystem.components.RemnaNavRow
import com.dong.remna.core.designsystem.components.RemnaUsageBar
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaControlHeight
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaSpacing
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.handoff.HandOff
import com.dong.remna.core.domain.language.AppLanguage
import com.dong.remna.core.domain.usage.Plan
import com.dong.remna.core.domain.usage.ScanUsage
import com.dong.remna.core.ui.appLanguageName
import com.dong.remna.core.ui.currentAppLanguage
import com.dong.remna.core.ui.handoff.open
import com.dong.remna.core.ui.handoff.openCustomTab
import com.dong.remna.core.ui.scanResetLabel
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * The two legal pages of the landing site, and the page of Google Play that ends a subscription.
 *
 * - The legal pages open in a Custom Tab, over the app. Back returns to Profile (2026-11-10).
 * - The subscription page goes to Google Play with `HandOff.OpenLink`. Only Google Play can end a
 *   subscription.
 * - The subscription page opens on Remnas Pro: `sku` is the product id, `package` the app id.
 * - The legal pages have a Vietnamese translation under `/vi/` (2026-11-19). See [privacyUrl].
 */
internal const val PRIVACY_URL = "https://remnas.app/privacy/"
internal const val TERMS_URL = "https://remnas.app/terms/"
internal const val PRIVACY_URL_VI = "https://remnas.app/vi/privacy/"
internal const val TERMS_URL_VI = "https://remnas.app/vi/terms/"
internal const val PLAY_SUBSCRIPTIONS_URL =
    "https://play.google.com/store/account/subscriptions?sku=remnas_pro&package=com.dong.remnas"

/** The privacy policy in the language of the app. The English page is the one that counts. */
internal fun privacyUrl(language: AppLanguage): String = when (language) {
    AppLanguage.English -> PRIVACY_URL
    AppLanguage.Vietnamese -> PRIVACY_URL_VI
}

/** The terms in the language of the app. */
internal fun termsUrl(language: AppLanguage): String = when (language) {
    AppLanguage.English -> TERMS_URL
    AppLanguage.Vietnamese -> TERMS_URL_VI
}

/**
 * @param onOpenSettings the User settings row.
 * @param onOpenFeedback the Help & feedback row.
 * @param onOpenPaywall the Pro banner, and the Subscription row on the free plan.
 */
@Composable
fun ProfileRoute(
    onOpenSettings: () -> Unit,
    onOpenFeedback: () -> Unit,
    onOpenPaywall: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val language = currentAppLanguage()
    var linkFailed by remember { mutableStateOf(false) }
    val openLink: (String) -> Unit = { url -> linkFailed = !context.open(HandOff.OpenLink(url)) }
    val openPage: (String) -> Unit = { url -> linkFailed = !context.openCustomTab(url) }

    // Also when the user comes back from the paywall or from another app, like the list of Home.
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose {}
    }

    ProfileScreen(
        uiState = uiState,
        onOpenSettings = onOpenSettings,
        // A Pro user manages the subscription in Google Play. The app cannot end it.
        onOpenSubscription = {
            if (uiState.usage?.plan == Plan.Pro) openLink(PLAY_SUBSCRIPTIONS_URL) else onOpenPaywall()
        },
        onOpenFeedback = onOpenFeedback,
        onLeaveReview = { linkFailed = !context.open(HandOff.PlayStoreReview) },
        onOpenPaywall = onOpenPaywall,
        onOpenPrivacy = { openPage(privacyUrl(language)) },
        onOpenTerms = { openPage(termsUrl(language)) },
        language = language,
        onPickLanguage = viewModel::pickLanguage,
        linkFailed = linkFailed,
        modifier = modifier,
    )
}

/**
 * The Profile tab, from top to bottom: the account, the Pro banner (free plan only), the scan
 * usage, the rows that open screens of the app, and the rows that open a web page.
 *
 * It is a tab like Home and Library, so the nav bar shows over it and it has no back arrow.
 * `RemnaNavDisplay` draws the bar. This screen scrolls, and it leaves room for the bar under its
 * last row.
 *
 * Sign out and Delete account are on the User settings screen.
 *
 * @param language the value of the Language row. The default reads the configuration.
 * @param onPickLanguage a language picked in the sheet of the Language row.
 * @param linkFailed no app on the phone could open the last link. The sentence shows under the
 *   rows.
 */
@Composable
internal fun ProfileScreen(
    uiState: ProfileUiState,
    modifier: Modifier = Modifier,
    onOpenSettings: () -> Unit = {},
    onOpenSubscription: () -> Unit = {},
    onOpenFeedback: () -> Unit = {},
    onLeaveReview: () -> Unit = {},
    onOpenPaywall: () -> Unit = {},
    onOpenPrivacy: () -> Unit = {},
    onOpenTerms: () -> Unit = {},
    language: AppLanguage = currentAppLanguage(),
    onPickLanguage: (AppLanguage) -> Unit = {},
    linkFailed: Boolean = false,
) {
    val usage = uiState.usage
    var showLanguageSheet by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize().background(RemnaColors.Background)) {
        Column(
            verticalArrangement = Arrangement.spacedBy(RemnaSpacing.Medium),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                // The nav bar is RemnaNavBarClearance tall, measured from the top of the system
                // navigation bar. The padding is inside the scroll, so the last row can scroll
                // to a place above the bar.
                .navigationBarsPadding()
                .padding(start = ScreenGutter, end = ScreenGutter, top = 4.dp, bottom = RemnaNavBarClearance),
        ) {
            Text(
                text = stringResource(R.string.profile_title),
                style = RemnaTextStyles.AppTitle,
                color = RemnaColors.Heading,
                modifier = Modifier.height(TitleHeight),
            )
            AccountCard(uiState)
            if (usage?.plan == Plan.Free) ProBanner(onOpenPaywall)
            if (usage != null) UsageCard(usage)

            RemnaCard(padding = 0.dp, gap = 0.dp, modifier = Modifier.fillMaxWidth()) {
                RemnaNavRow(label = stringResource(R.string.profile_row_settings), onClick = onOpenSettings)
                RemnaNavRow(
                    label = stringResource(R.string.profile_row_language),
                    onClick = { showLanguageSheet = true },
                    value = appLanguageName(language),
                )
                RemnaNavRow(
                    label = stringResource(R.string.profile_row_subscription),
                    onClick = onOpenSubscription,
                    value = when (usage?.plan) {
                        Plan.Free -> stringResource(R.string.profile_plan_free)
                        Plan.Pro -> stringResource(R.string.profile_plan_pro)
                        null -> null
                    },
                )
                RemnaNavRow(
                    label = stringResource(R.string.profile_row_feedback),
                    onClick = onOpenFeedback,
                )
                RemnaNavRow(
                    label = stringResource(R.string.profile_row_review),
                    onClick = onLeaveReview,
                    last = true,
                )
            }

            RemnaCard(padding = 0.dp, gap = 0.dp, modifier = Modifier.fillMaxWidth()) {
                RemnaNavRow(label = stringResource(R.string.profile_row_privacy), onClick = onOpenPrivacy)
                RemnaNavRow(label = stringResource(R.string.profile_row_terms), onClick = onOpenTerms, last = true)
            }

            if (linkFailed) {
                Text(
                    text = stringResource(R.string.error_no_app_for_hand_off),
                    style = RemnaTextStyles.DetailSecondary,
                    color = RemnaColors.Error,
                )
            }
        }
    }

    if (showLanguageSheet) {
        LanguageSheet(current = language, onPick = onPickLanguage, onDismiss = { showLanguageSheet = false })
    }
}

/** A circle with one letter, then the name (when the user set one) and the email. */
@Composable
private fun AccountCard(uiState: ProfileUiState) {
    RemnaCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RemnaSpacing.Medium),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(RemnaControlHeight.Chip)
                    .clip(RemnaRadii.Pill)
                    .background(RemnaColors.PrimarySoft)
                    // The letter repeats the name next to it, so TalkBack skips it.
                    .clearAndSetSemantics {},
            ) {
                Text(text = uiState.initial, style = RemnaTextStyles.RowTitle, color = RemnaColors.OnPrimarySoft)
            }
            Column(modifier = Modifier.weight(1f)) {
                val name = uiState.displayName
                if (name != null) {
                    Text(text = name, style = RemnaTextStyles.RowTitle, color = RemnaColors.Heading)
                    Text(text = uiState.email, style = RemnaTextStyles.DetailSecondary, color = RemnaColors.Muted)
                } else {
                    Text(text = uiState.email, style = RemnaTextStyles.DetailPrimary, color = RemnaColors.Heading)
                }
            }
        }
    }
}

@Composable
private fun ProBanner(onOpenPaywall: () -> Unit) {
    RemnaCard(gap = RemnaSpacing.Small, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.profile_pro_title),
            style = RemnaTextStyles.HomeCardTitle,
            color = RemnaColors.Heading,
        )
        Text(
            text = stringResource(R.string.profile_pro_body),
            style = RemnaTextStyles.Body,
            color = RemnaColors.Body,
        )
        RemnaButton(
            label = stringResource(R.string.profile_pro_button),
            onClick = onOpenPaywall,
            height = RemnaControlHeight.Secondary,
            modifier = Modifier.fillMaxWidth().padding(top = RemnaSpacing.Small),
        )
    }
}

/**
 * "2 of 3 scans left this week", the bar, and when the next week starts.
 *
 * - The bar fills by the scans left, like the text above it.
 * - With no scan left, the bar has the warning look, and the line with the next week is bold
 *   [RemnaColors.Warning]: that line is then the most useful fact on the card.
 */
@Composable
private fun UsageCard(usage: ScanUsage) {
    val noneLeft = usage.left == 0
    RemnaCard(gap = RemnaSpacing.Small, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.profile_usage_left, usage.left, usage.limit),
            style = RemnaTextStyles.RowTitle,
            color = RemnaColors.Heading,
        )
        RemnaUsageBar(left = usage.left, limit = usage.limit)
        Text(
            text = stringResource(R.string.profile_usage_reset, scanResetLabel(usage.resetsAt)),
            style = if (noneLeft) {
                RemnaTextStyles.RowSubtitle.copy(fontWeight = FontWeight.SemiBold)
            } else {
                RemnaTextStyles.RowSubtitle
            },
            color = if (noneLeft) RemnaColors.Warning else RemnaColors.Muted,
        )
    }
}

/** The side padding and the title height of the three tab screens. Home and Library use the same. */
private val ScreenGutter = 20.dp
private val TitleHeight = 52.dp

private val PreviewUsage = ScanUsage(
    plan = Plan.Free,
    used = 1,
    limit = 3,
    resetsAt = Instant.parse("2026-10-19T00:00:00Z"),
)

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun ProfileScreenFreePreview() {
    RemnaTheme {
        ProfileScreen(uiState = ProfileUiState(email = "an@example.com", displayName = "An", usage = PreviewUsage))
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun ProfileScreenProPreview() {
    RemnaTheme {
        ProfileScreen(
            uiState = ProfileUiState(
                email = "an@example.com",
                usage = PreviewUsage.copy(plan = Plan.Pro, used = 12, limit = 30),
            ),
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun ProfileScreenNoScanLeftPreview() {
    RemnaTheme {
        ProfileScreen(uiState = ProfileUiState(email = "an@example.com", usage = PreviewUsage.copy(used = 3)))
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun ProfileScreenNoUsagePreview() {
    RemnaTheme { ProfileScreen(uiState = ProfileUiState(email = "an@example.com"), linkFailed = true) }
}
