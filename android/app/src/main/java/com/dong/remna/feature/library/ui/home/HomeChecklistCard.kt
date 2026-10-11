package com.dong.remna.feature.library.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dong.remna.R
import com.dong.remna.core.designsystem.components.RemnaCard
import com.dong.remna.core.designsystem.components.RemnaIcon
import com.dong.remna.core.designsystem.components.RemnaIconName
import com.dong.remna.core.designsystem.components.RemnaTextButton
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.onboarding.ChecklistStep

/**
 * "Get started": the three things a new user does before Remnas is part of their routine.
 *
 * It sits on Home, not in a separate flow, so it never blocks the user. A done row stays in the list
 * with a check and the word "Done", so the user can see how far they are. Hide removes the whole
 * card for good.
 */
@Composable
internal fun HomeChecklistCard(
    done: Set<ChecklistStep>,
    onStepClick: (ChecklistStep) -> Unit,
    onHide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    RemnaCard(padding = 16.dp, gap = 2.dp, modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(R.string.checklist_title),
                style = RemnaTextStyles.RowTitle,
                fontWeight = FontWeight.Bold,
                color = RemnaColors.Heading,
            )
            Text(
                text = stringResource(R.string.checklist_progress, done.size, ChecklistStep.entries.size),
                style = RemnaTextStyles.RowSubtitle,
                color = RemnaColors.Muted,
                modifier = Modifier.weight(1f),
            )
            RemnaTextButton(label = stringResource(R.string.checklist_hide), onClick = onHide)
        }

        ChecklistStep.entries.forEach { step ->
            ChecklistRow(step = step, done = step in done, onClick = { onStepClick(step) })
        }
    }
}

@Composable
private fun ChecklistRow(step: ChecklistStep, done: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RemnaRadii.FieldShape)
            // A done step has nothing left to do, so it is not a button any more.
            .then(if (done) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick))
            .padding(vertical = 7.dp)
            // One node for TalkBack: the title and the line under it are one message.
            .semantics(mergeDescendants = true) {},
    ) {
        StatusMark(done)
        Column(verticalArrangement = Arrangement.spacedBy(1.dp), modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(step.titleRes()),
                style = RemnaTextStyles.DateTimeValue,
                fontWeight = FontWeight.SemiBold,
                color = if (done) RemnaColors.Muted else RemnaColors.Heading,
            )
            Text(
                text = stringResource(if (done) R.string.checklist_done else step.bodyRes()),
                style = RemnaTextStyles.FieldNote,
                color = RemnaColors.Muted,
            )
        }
        if (!done) RemnaIcon(name = RemnaIconName.Chevron, size = 18.dp, tint = RemnaColors.IconMuted)
    }
}

@Composable
private fun StatusMark(done: Boolean) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .then(
                if (done) {
                    Modifier.background(RemnaColors.Success)
                } else {
                    Modifier.border(2.dp, RemnaColors.Outline, CircleShape)
                },
            ),
    ) {
        if (done) RemnaIcon(name = RemnaIconName.Check, size = 15.dp, tint = RemnaColors.OnPrimary)
    }
}

private fun ChecklistStep.titleRes(): Int = when (this) {
    ChecklistStep.TrySample -> R.string.checklist_try_sample
    ChecklistStep.ShareScreenshot -> R.string.checklist_share
    ChecklistStep.SaveOwnItem -> R.string.checklist_save
}

private fun ChecklistStep.bodyRes(): Int = when (this) {
    ChecklistStep.TrySample -> R.string.checklist_try_sample_body
    ChecklistStep.ShareScreenshot -> R.string.checklist_share_body
    ChecklistStep.SaveOwnItem -> R.string.checklist_save_body
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
@Composable
private fun HomeChecklistCardPreview() {
    RemnaTheme {
        HomeChecklistCard(
            done = setOf(ChecklistStep.TrySample),
            onStepClick = {},
            onHide = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}
