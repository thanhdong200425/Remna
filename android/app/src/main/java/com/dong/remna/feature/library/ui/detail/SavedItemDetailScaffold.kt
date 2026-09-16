package com.dong.remna.feature.library.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dong.remna.R
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.designsystem.components.RemnaButton
import com.dong.remna.core.designsystem.components.RemnaButtonVariant
import com.dong.remna.core.designsystem.components.RemnaCard
import com.dong.remna.core.designsystem.components.RemnaHeaderAction
import com.dong.remna.core.designsystem.components.RemnaIconName
import com.dong.remna.core.designsystem.components.RemnaScreenHeader
import com.dong.remna.core.designsystem.components.RemnaTextButton
import com.dong.remna.core.designsystem.components.RemnaTextButtonTone
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.domain.library.ScreenshotAccess
import com.dong.remna.core.ui.ScreenshotImage
import com.dong.remna.core.ui.domainErrorMessage

/**
 * The frame both detail screens share: header with the screenshot toggle, scrolling body, and a
 * bottom action area that always ends in the destructive delete.
 *
 * Extracted because the two screens are the same screen with different rows in the middle, and
 * because the delete-failure rule is one rule that must read the same on both.
 */
@Composable
internal fun SavedItemDetailScaffold(
    uiState: SavedItemDetailUiState,
    title: String,
    loadingLabel: String,
    screenshotLabel: String,
    deleteLabel: String,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onToggleScreenshot: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
    secondaryAction: @Composable (() -> Unit)? = null,
    body: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxSize().background(RemnaColors.Background)) {
        RemnaScreenHeader(
            title = title,
            onLeadingClick = onBack,
            action = if (uiState.canShowScreenshot) {
                RemnaHeaderAction(
                    icon = RemnaIconName.Image,
                    label = stringResource(
                        if (uiState.showScreenshot) {
                            R.string.item_screenshot_hide
                        } else {
                            R.string.item_screenshot_show
                        },
                    ),
                    onClick = onToggleScreenshot,
                )
            } else {
                null
            },
        )

        val item = uiState.item
        if (item == null) {
            // Before anything has arrived the screen is one card: the loading line, or the reason
            // it failed with a way to try again. Back still works, so the user is never trapped.
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(20.dp),
            ) {
                RemnaCard {
                    Text(
                        text = uiState.error?.let { domainErrorMessage(it) } ?: loadingLabel,
                        style = RemnaTextStyles.DetailPrimary,
                        color = if (uiState.error != null) RemnaColors.Error else RemnaColors.Muted,
                    )
                }
                if (uiState.error != null) {
                    RemnaButton(
                        label = stringResource(R.string.item_retry),
                        onClick = onRetry,
                        variant = RemnaButtonVariant.Tonal,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            return@Column
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 16.dp),
        ) {
            if (uiState.showScreenshot) {
                item.screenshot?.let { access -> Screenshot(access, screenshotLabel) }
            }

            body()

            uiState.error?.let { error ->
                Text(
                    text = deleteErrorMessage(error),
                    style = RemnaTextStyles.DetailSecondary,
                    color = RemnaColors.Error,
                )
            }
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp),
        ) {
            secondaryAction?.invoke()
            RemnaTextButton(
                label = deleteLabel,
                onClick = onDeleteClick,
                tone = RemnaTextButtonTone.Danger,
                enabled = !uiState.busy,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun Screenshot(access: ScreenshotAccess, label: String) {
    ScreenshotImage(
        access = access,
        contentDescription = label,
        modifier = Modifier
            .fillMaxWidth()
            .height(300.dp)
            .clip(RemnaRadii.CardShape)
            .background(RemnaColors.SurfaceTonal),
    )
}

/**
 * Only the device half of a delete can produce these two, so they are the signal that the calendar
 * event was the thing that would not go. The draft screen's calendar copy cannot be reused here —
 * it says "to add this event" and "tap Create event", which is the wrong screen and the wrong verb.
 */
@Composable
private fun deleteErrorMessage(error: DomainError): String = when (error) {
    DomainError.CalendarPermissionRequired,
    DomainError.CalendarWriteFailed,
    -> stringResource(R.string.item_event_delete_failed)

    else -> domainErrorMessage(error)
}
