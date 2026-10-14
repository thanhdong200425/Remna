@file:OptIn(ExperimentalTime::class)

package com.dong.remna.feature.subscription.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dong.remna.R
import com.dong.remna.core.designsystem.components.RemnaButton
import com.dong.remna.core.designsystem.components.RemnaButtonVariant
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaSpacing
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.usage.Plan
import com.dong.remna.core.domain.usage.ScanUsage
import com.dong.remna.core.ui.scanResetLabel
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** What the server blocked. It decides the second sentence of the sheet. */
enum class ScanLimitCause {
    /** A new screenshot on Preview. The server saved nothing. */
    Screenshot,

    /** A switch to another kind. The screenshot and its draft are still saved. */
    KindSwitch,
}

/**
 * Says that the user has no scan left this week. `RemnaNavDisplay` shows it over Preview, or over
 * the draft after a blocked kind switch.
 *
 * A Material 3 `ModalBottomSheet`, like the export sheet of the library.
 *
 * @param onSeePro closes the sheet and opens the paywall.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanLimitSheet(
    cause: ScanLimitCause,
    onSeePro: () -> Unit,
    onDismiss: () -> Unit,
    viewModel: ScanLimitViewModel = hiltViewModel(),
) {
    val usage by viewModel.usage.collectAsStateWithLifecycle()

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = RemnaColors.Background) {
        ScanLimitContent(usage = usage, cause = cause, onSeePro = onSeePro, onDismiss = onDismiss)
    }
}

/**
 * The content of the sheet, on its own so a test and a preview can show it without a sheet.
 *
 * A Pro user gets no "See Remnas Pro": there is no larger plan to offer. The one button then
 * says "OK".
 *
 * @param usage null when the app could not load the numbers. The texts then name no number and
 *   no day.
 */
@Composable
internal fun ScanLimitContent(
    usage: ScanUsage?,
    cause: ScanLimitCause,
    modifier: Modifier = Modifier,
    onSeePro: () -> Unit = {},
    onDismiss: () -> Unit = {},
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(RemnaSpacing.Medium),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = RemnaSpacing.Medium)
            .padding(bottom = RemnaSpacing.Medium)
            .navigationBarsPadding(),
    ) {
        Text(
            text = if (usage != null) {
                stringResource(R.string.scan_limit_title, usage.limit)
            } else {
                stringResource(R.string.scan_limit_title_unknown)
            },
            style = RemnaTextStyles.ScreenTitle,
            color = RemnaColors.Heading,
        )
        Text(text = scanLimitBody(usage, cause), style = RemnaTextStyles.Body, color = RemnaColors.Body)

        // One under the other, so both labels fit a narrow phone at the large font size.
        Column(verticalArrangement = Arrangement.spacedBy(RemnaSpacing.Small)) {
            if (usage?.plan == Plan.Pro) {
                RemnaButton(
                    label = stringResource(R.string.dialog_ok),
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                RemnaButton(
                    label = stringResource(R.string.scan_limit_see_pro),
                    onClick = onSeePro,
                    modifier = Modifier.fillMaxWidth(),
                )
                RemnaButton(
                    label = stringResource(R.string.scan_limit_not_now),
                    onClick = onDismiss,
                    variant = RemnaButtonVariant.Outlined,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun scanLimitBody(usage: ScanUsage?, cause: ScanLimitCause): String = when (cause) {
    ScanLimitCause.Screenshot -> if (usage != null) {
        stringResource(R.string.scan_limit_body, scanResetLabel(usage.resetsAt))
    } else {
        stringResource(R.string.scan_limit_body_unknown)
    }

    ScanLimitCause.KindSwitch -> if (usage != null) {
        stringResource(R.string.scan_limit_body_switch, scanResetLabel(usage.resetsAt))
    } else {
        stringResource(R.string.scan_limit_body_switch_unknown)
    }
}

private val PreviewUsage = ScanUsage(
    plan = Plan.Free,
    used = 3,
    limit = 3,
    resetsAt = Instant.parse("2026-10-19T00:00:00Z"),
)

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
@Composable
private fun ScanLimitContentPreview() {
    RemnaTheme { ScanLimitContent(usage = PreviewUsage, cause = ScanLimitCause.Screenshot) }
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
@Composable
private fun ScanLimitContentProPreview() {
    RemnaTheme {
        ScanLimitContent(
            usage = PreviewUsage.copy(plan = Plan.Pro, used = 30, limit = 30),
            cause = ScanLimitCause.KindSwitch,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
@Composable
private fun ScanLimitContentUnknownPreview() {
    RemnaTheme { ScanLimitContent(usage = null, cause = ScanLimitCause.Screenshot) }
}
