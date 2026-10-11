package com.dong.remna.feature.onboarding.ui.shareguide

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dong.remna.R
import com.dong.remna.core.designsystem.components.RemnaButton
import com.dong.remna.core.designsystem.components.RemnaCard
import com.dong.remna.core.designsystem.components.RemnaHeaderLeading
import com.dong.remna.core.designsystem.components.RemnaIcon
import com.dong.remna.core.designsystem.components.RemnaIconName
import com.dong.remna.core.designsystem.components.RemnaScreenHeader
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.ui.DemoHeader
import com.dong.remna.core.ui.DemoStep
import com.dong.remna.core.ui.PeekMascot
import com.dong.remna.feature.onboarding.ui.navigation.DemoResult

/**
 * "Share from any app": how to reach Remnas through the Android Share Sheet.
 *
 * This is the habit the whole product depends on, and it happens outside the app, so the screen
 * draws a share menu instead of describing one. The drawing is generic on purpose: the real menu
 * looks different on a Pixel and on a Samsung, and a copy of one of them would be wrong on the other.
 *
 * @param demo how the sample demo before this screen ended. Null when the screen was opened from
 *   the Home checklist, where there was no sample.
 */
@Composable
fun ShareGuideRoute(demo: DemoResult?, onDone: () -> Unit, modifier: Modifier = Modifier) {
    // System Back is handled at the navigation root, which records the guide as seen too.
    ShareGuideScreen(demo = demo, onDone = onDone, modifier = modifier)
}

@Composable
internal fun ShareGuideScreen(demo: DemoResult?, onDone: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxSize().background(RemnaColors.Background)) {
        if (demo != null) {
            // The last step of the demo. It has no Skip: Got it ends the demo.
            DemoHeader(
                step = DemoStep.shareGuide(demo.steps),
                title = stringResource(R.string.share_guide_title),
                help = stringResource(R.string.share_guide_body),
                leading = RemnaHeaderLeading.Close,
                onLeadingClick = onDone,
            )
        } else {
            RemnaScreenHeader(
                title = stringResource(R.string.share_guide_title),
                leading = RemnaHeaderLeading.Close,
                onLeadingClick = onDone,
            )
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 2.dp, bottom = 16.dp),
        ) {
            if (demo == null) {
                // In the demo this sentence is in the header.
                Text(
                    text = stringResource(R.string.share_guide_body),
                    style = RemnaTextStyles.ItemBody,
                    color = RemnaColors.Muted,
                )
            } else {
                SampleResultNote(saved = demo.saved)
            }

            ShareMenuDrawing()

            RemnaCard(padding = 16.dp, gap = 11.dp, modifier = Modifier.fillMaxWidth()) {
                Step(number = 1, text = stringResource(R.string.share_guide_step_1))
                Step(number = 2, text = stringResource(R.string.share_guide_step_2))
                Step(number = 3, text = stringResource(R.string.share_guide_step_3))
            }
        }

        RemnaButton(
            label = stringResource(R.string.share_guide_done),
            onClick = onDone,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp)
                .navigationBarsPadding(),
        )
    }
}

/** What happened to the sample, in the success tint when it was saved. */
@Composable
private fun SampleResultNote(saved: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RemnaRadii.FieldShape)
            .background(if (saved) RemnaColors.SuccessSoft else RemnaColors.SurfaceTonal)
            .padding(horizontal = 13.dp, vertical = 10.dp),
    ) {
        RemnaIcon(
            name = if (saved) RemnaIconName.Check else RemnaIconName.Trash,
            size = 18.dp,
            tint = if (saved) RemnaColors.Success else RemnaColors.Muted,
        )
        Text(
            text = stringResource(if (saved) R.string.share_guide_saved else R.string.share_guide_discarded),
            style = RemnaTextStyles.RowSubtitle,
            fontWeight = FontWeight.Medium,
            color = if (saved) RemnaColors.Success else RemnaColors.Body,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * A simple Android share menu: the screenshot on top, then a row of apps with Remnas marked.
 *
 * Read as one node, "Share menu with Save to Remnas". The app names inside it are decoration.
 *
 * The drawing does not follow the font size setting. It is a picture of another screen, and four
 * app names at the large font size do not fit in one row on a 320dp phone: "Save to Remnas" was
 * cut there. The three steps under the drawing say the same thing as text that does follow it.
 */
@Composable
private fun ShareMenuDrawing() {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density = density.density, fontScale = 1f)) {
        ShareMenuCard()
    }
}

@Composable
private fun ShareMenuCard() {
    val label = stringResource(R.string.share_guide_mock_label)
    RemnaCard(
        padding = 16.dp,
        gap = 14.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = label },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(width = 32.dp, height = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(RemnaColors.SurfaceTonal),
            ) {
                RemnaIcon(name = RemnaIconName.Image, size = 18.dp, tint = RemnaColors.Muted)
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                // Grey bars, not text: the drawing stands for any screenshot.
                PlaceholderBar(width = 120.dp, color = RemnaColors.SurfaceTonal)
                PlaceholderBar(width = 72.dp, color = RemnaColors.Divider)
            }
            RemnaIcon(name = RemnaIconName.Share, size = 20.dp, tint = RemnaColors.Primary)
        }

        // Equal weights, not fixed widths: four fixed columns do not fit a 320dp phone.
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
            val target = Modifier.weight(1f)
            ShareTarget(stringResource(R.string.share_guide_app_messages), target) { OtherAppIcon(MessagesTint) }
            ShareTarget(stringResource(R.string.share_guide_app_mail), target) { OtherAppIcon(MailTint) }
            ShareTarget(stringResource(R.string.share_guide_app_notes), target) { OtherAppIcon(NotesTint) }
            ShareTarget(stringResource(R.string.share_target_label), target, highlighted = true) { RemnasAppIcon() }
        }
    }
}

@Composable
private fun PlaceholderBar(width: Dp, color: Color) {
    Box(Modifier.size(width = width, height = 8.dp).clip(RemnaRadii.Pill).background(color))
}

@Composable
private fun ShareTarget(
    label: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    icon: @Composable () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier,
    ) {
        // Every icon has the space of the ring, so the four icons stay on one line.
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(AppIconSize + RingSpace * 2)
                .then(if (highlighted) Modifier.border(2.5.dp, RemnaColors.Primary, CircleShape) else Modifier),
        ) {
            icon()
        }
        Text(
            text = label,
            style = RemnaTextStyles.FieldNote,
            color = if (highlighted) RemnaColors.PrimaryInk else RemnaColors.Body,
            fontWeight = if (highlighted) FontWeight.Bold else null,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Another app in the menu: a plain circle. It has no symbol, so it does not look like a real app. */
@Composable
private fun OtherAppIcon(color: Color) {
    Box(Modifier.size(AppIconSize).clip(CircleShape).background(color))
}

/**
 * The Remnas launcher icon, so the user knows what to look for in the real menu: Peek on cobalt.
 * Peek is wider than a third of the circle and starts below the middle, as on the launcher icon.
 */
@Composable
private fun RemnasAppIcon() {
    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = Modifier
            .size(AppIconSize)
            .clip(CircleShape)
            .background(colorResource(R.color.brand_cobalt)),
    ) {
        PeekMascot(eyeOpen = { 1f }, modifier = Modifier.width(32.dp).offset(y = 9.dp))
    }
}

@Composable
private fun Step(number: Int, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(24.dp).clip(CircleShape).background(RemnaColors.PrimarySoft),
        ) {
            Text(text = number.toString(), style = RemnaTextStyles.BadgeLabel, color = RemnaColors.PrimaryInk)
        }
        Text(
            text = text,
            style = RemnaTextStyles.Body,
            color = RemnaColors.Body,
            modifier = Modifier.weight(1f).padding(top = 2.dp),
        )
    }
}

private val AppIconSize = 46.dp
private val RingSpace = 5.dp

// The three other apps in the approved drawing. They are not in RemnaColors, because they stand
// for apps that are not Remnas and are used nowhere else.
private val MessagesTint = Color(0xFFBFD3F2)
private val MailTint = Color(0xFFF4C7C3)
private val NotesTint = Color(0xFFF7E3A1)

@Preview(showBackground = true, widthDp = 360, heightDp = 780)
@Composable
private fun ShareGuideAfterDemoPreview() {
    RemnaTheme { ShareGuideScreen(demo = DemoResult(saved = true, steps = DemoStep.EVENT_TOTAL), onDone = {}) }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 780)
@Composable
private fun ShareGuideFromChecklistPreview() {
    RemnaTheme { ShareGuideScreen(demo = null, onDone = {}) }
}
