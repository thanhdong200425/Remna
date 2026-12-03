package com.dong.remna.feature.onboarding.ui.intro

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.dong.remna.R
import com.dong.remna.core.designsystem.theme.RemnaControlHeight
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.language.AppLanguage
import com.dong.remna.core.ui.DarkSystemBars
import com.dong.remna.core.ui.KindSticker
import com.dong.remna.core.ui.appLanguageName
import com.dong.remna.core.ui.currentAppLanguage
import kotlinx.coroutines.launch

/**
 * The seven kinds the intro shows, in order, each with the app its result goes to.
 *
 * The intro names every kind. The reminder was added on 2026-10-12, and the note works since
 * step 5 (2026-10-13). The sample picker is different: it lists only the kinds that have a sample.
 */
internal enum class IntroKind(val sticker: KindSticker, @StringRes val label: Int, @StringRes val goesTo: Int) {
    Event(KindSticker.Event, R.string.intro_kind_event, R.string.intro_to_calendar),
    Word(KindSticker.Word, R.string.intro_kind_word, R.string.intro_to_anki),
    Place(KindSticker.Place, R.string.intro_kind_place, R.string.intro_to_maps),
    Contact(KindSticker.Contact, R.string.intro_kind_contact, R.string.intro_to_contacts),
    Task(KindSticker.Task, R.string.intro_kind_task, R.string.intro_to_todo),
    Reminder(KindSticker.Reminder, R.string.intro_kind_reminder, R.string.intro_to_reminder),
    Note(KindSticker.Note, R.string.intro_kind_note, R.string.intro_to_notes),
}

/** The three intro pages: what goes in, what Remnas finds, and where the result goes. */
private enum class IntroPage(@StringRes val title: Int, @StringRes val body: Int) {
    ScreenshotToResult(R.string.intro_title_1, R.string.intro_body_1),
    Kinds(R.string.intro_title_2, R.string.intro_body_2),
    KindToApp(R.string.intro_title_3, R.string.intro_body_3),
}

/**
 * The intro: three pages on brand cobalt, before Sign in. The user chose this look on 2026-10-11.
 *
 * Each page is one full cobalt screen, like the splash. The picture takes the free space, and the
 * white title and text are at the bottom, above the lime button. It does not use the two-part
 * layout of the Sign in screen.
 *
 * The user moves with the button or with a swipe. System Back opens the page before, and leaves
 * the app on the first page.
 *
 * The first page also has the language button, at the top left (2026-11-19). A new user can pick
 * English or Tiếng Việt before reading the rest. A pick recreates the Activity, and the intro
 * opens again on its first page in the new language.
 *
 * @param onDone Get started on the last page, or Skip on any page. The caller records that the
 *   intro was seen, and Sign in opens.
 */
@Composable
fun IntroScreen(onDone: () -> Unit, modifier: Modifier = Modifier, viewModel: IntroViewModel = hiltViewModel()) {
    IntroContent(onDone = onDone, onPickLanguage = viewModel::pickLanguage, modifier = modifier)
}

/**
 * The intro without its ViewModel, so a test and a preview can show it.
 *
 * @param language the language of the button. The default reads the configuration.
 */
@Composable
internal fun IntroContent(
    onDone: () -> Unit,
    onPickLanguage: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier,
    language: AppLanguage = currentAppLanguage(),
) {
    val pages = IntroPage.entries
    val pagerState = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val isLastPage = pagerState.currentPage == pages.lastIndex

    DarkSystemBars()
    BackHandler(enabled = pagerState.currentPage > 0) {
        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
    }

    Box(modifier = modifier.fillMaxSize().background(colorResource(R.color.brand_cobalt))) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { index ->
                IntroPageContent(page = pages[index])
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 24.dp),
            ) {
                PageDots(count = pages.size, current = pagerState.currentPage)
                IntroButton(
                    label = stringResource(if (isLastPage) R.string.intro_start else R.string.intro_next),
                    onClick = {
                        if (isLastPage) {
                            onDone()
                        } else {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        }
                    },
                )
            }
        }

        // Over the pages, so it stays in place while they move.
        Text(
            text = stringResource(R.string.onboarding_skip),
            style = RemnaTextStyles.TextButtonLabel,
            color = Color.White,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(end = 8.dp)
                .clickable(role = Role.Button, onClick = onDone)
                .padding(horizontal = 14.dp, vertical = 13.dp),
        )

        // Same level and style as Skip. The art starts 44 dp lower, so the button never covers it.
        if (pagerState.currentPage == 0) {
            LanguageButton(
                current = language,
                onPick = onPickLanguage,
                modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(start = 8.dp),
            )
        }
    }
}

/** The name of the current language. A tap opens a menu with both languages. */
@Composable
private fun LanguageButton(current: AppLanguage, onPick: (AppLanguage) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Text(
            text = appLanguageName(current),
            style = RemnaTextStyles.TextButtonLabel,
            color = Color.White,
            modifier = Modifier
                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.language_change)) { open = true }
                .padding(horizontal = 14.dp, vertical = 13.dp),
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            AppLanguage.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(text = appLanguageName(option), style = RemnaTextStyles.FieldValue) },
                    onClick = {
                        open = false
                        onPick(option)
                    },
                    modifier = Modifier.semantics { selected = option == current },
                )
            }
        }
    }
}

@Composable
private fun IntroPageContent(page: IntroPage) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Below Skip, so the picture is never under it.
        val art = Modifier.weight(1f).fillMaxWidth().padding(top = 44.dp, bottom = 12.dp)
        when (page) {
            IntroPage.ScreenshotToResult -> ScreenshotToResultArt(art)
            IntroPage.Kinds -> KindsArt(art)
            IntroPage.KindToApp -> KindToAppArt(art)
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        ) {
            Text(
                text = stringResource(page.title),
                style = IntroTitleStyle,
                color = Color.White,
                modifier = Modifier.semantics { heading() },
            )
            Text(text = stringResource(page.body), style = RemnaTextStyles.ItemBody, color = IntroBodyColor)
        }
    }
}

/** One dot for each page. The dot of the current page is a short bar. */
@Composable
private fun PageDots(count: Int, current: Int) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
    ) {
        repeat(count) { index ->
            val selected = index == current
            val width by animateDpAsState(if (selected) 20.dp else 7.dp, label = "dotWidth")
            Box(
                Modifier
                    .width(width)
                    .height(7.dp)
                    .clip(RemnaRadii.Pill)
                    .background(if (selected) Color.White else Color.White.copy(alpha = 0.38f)),
            )
        }
    }
}

/**
 * The lime button of the intro. `RemnaButton` has no lime variant: its Harbor Blue fill is hard to
 * see on cobalt. The acquisition question (vc11) uses it too, because it has the same cobalt look.
 */
@Composable
internal fun IntroButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .height(RemnaControlHeight.Primary)
            .alpha(if (pressed) PRESSED_ALPHA else 1f)
            .clip(RemnaRadii.Pill)
            .background(colorResource(R.color.brand_lime))
            .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 22.dp),
    ) {
        Text(
            text = label,
            style = RemnaTextStyles.ButtonLabel,
            color = colorResource(R.color.brand_ink),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

internal val IntroTitleStyle = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight.ExtraBold,
    fontSize = 29.sp,
    lineHeight = 33.sp,
    letterSpacing = (-0.5).sp,
)

// The text colour on cobalt in the approved drawing: white with a little of the cobalt in it.
internal val IntroBodyColor = Color(0xFFDCE2FF)

private const val PRESSED_ALPHA = 0.85f

@Preview(widthDp = 360, heightDp = 780)
@Composable
private fun IntroScreenPreview() {
    RemnaTheme { IntroContent(onDone = {}, onPickLanguage = {}) }
}

@Preview(widthDp = 320, heightDp = 568, fontScale = 1.3f)
@Composable
private fun IntroScreenCompactPreview() {
    RemnaTheme { IntroContent(onDone = {}, onPickLanguage = {}, language = AppLanguage.Vietnamese) }
}
