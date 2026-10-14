package com.dong.remna.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dong.remna.R
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.analysis.AnalysisKind
import java.util.Locale

/**
 * How a kind is drawn wherever it appears — the badge, the row's icon tile, the detail header. Port
 * of `kindTone` in `expo/src/components/ui/type-badge.tsx`.
 *
 * [labelRes] rather than a literal, because the two words ("Event", "Word") are user-visible copy
 * and belong in `strings.xml` like the rest.
 */
data class RemnaKindTone(val background: Color, val color: Color, val icon: RemnaIconName, val labelRes: Int)

fun kindTone(kind: AnalysisKind): RemnaKindTone = when (kind) {
    AnalysisKind.Calendar -> RemnaKindTone(
        background = RemnaColors.PrimarySoft,
        color = RemnaColors.OnPrimarySoft,
        icon = RemnaIconName.Calendar,
        labelRes = R.string.kind_calendar,
    )

    AnalysisKind.Vocabulary -> RemnaKindTone(
        background = RemnaColors.SuccessSoft,
        color = RemnaColors.Success,
        icon = RemnaIconName.Word,
        labelRes = R.string.kind_vocabulary,
    )

    AnalysisKind.Place -> RemnaKindTone(
        background = RemnaColors.PlaceSoft,
        color = RemnaColors.Place,
        icon = RemnaIconName.Pin,
        labelRes = R.string.kind_place,
    )

    AnalysisKind.Contact -> RemnaKindTone(
        background = RemnaColors.ContactSoft,
        color = RemnaColors.Contact,
        icon = RemnaIconName.Profile,
        labelRes = R.string.kind_contact,
    )

    AnalysisKind.Task -> RemnaKindTone(
        background = RemnaColors.TaskSoft,
        color = RemnaColors.Task,
        icon = RemnaIconName.Check,
        labelRes = R.string.kind_task,
    )

    AnalysisKind.Reminder -> RemnaKindTone(
        background = RemnaColors.ReminderSoft,
        color = RemnaColors.Reminder,
        icon = RemnaIconName.Bell,
        labelRes = R.string.kind_reminder,
    )

    AnalysisKind.Note -> RemnaKindTone(
        background = RemnaColors.NoteSoft,
        color = RemnaColors.Note,
        icon = RemnaIconName.Notes,
        labelRes = R.string.kind_note,
    )
}

/** The small capsule that says what a saved item is. Port of `TypeBadge`. */
@Composable
fun RemnaTypeBadge(kind: AnalysisKind, modifier: Modifier = Modifier) {
    val tone = kindTone(kind)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .height(28.dp)
            .clip(RemnaRadii.Pill)
            .background(tone.background)
            .padding(horizontal = 12.dp),
    ) {
        RemnaIcon(name = tone.icon, size = 14.dp, tint = tone.color)
        Text(
            text = stringResource(tone.labelRes).uppercase(Locale.ROOT),
            style = RemnaTextStyles.BadgeLabel,
            color = tone.color,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
@Composable
private fun RemnaTypeBadgePreview() {
    RemnaTheme {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            RemnaTypeBadge(kind = AnalysisKind.Calendar)
            RemnaTypeBadge(kind = AnalysisKind.Vocabulary)
        }
    }
}
