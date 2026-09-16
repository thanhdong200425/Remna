package com.dong.remna.feature.draft.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dong.remna.R
import com.dong.remna.core.common.TimeZoneOption
import com.dong.remna.core.common.searchTimeZones
import com.dong.remna.core.common.timeZoneOptions
import com.dong.remna.core.designsystem.components.RemnaFormField
import com.dong.remna.core.designsystem.components.RemnaSectionLabel
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import kotlinx.datetime.TimeZone

/**
 * The timezone picker: a bottom sheet at half height, dragged to full screen when the user wants
 * more of the list.
 *
 * New UI with no Expo counterpart. The shipping app asks the user to type an IANA id such as
 * `Asia/Ho_Chi_Minh` into a plain text box, which is rough on a phone keyboard and turns one wrong
 * character into a blocked confirm. Approved as a replacement on 2026-09-13, and shaped as a sheet
 * on 2026-09-14.
 *
 * The device's own zone is pinned above the full list, because it is the answer most of the time and
 * scrolling six hundred rows to reach it would be absurd.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeZoneSheet(selectedId: String, onChosen: (String) -> Unit, onDismiss: () -> Unit) {
    // skipPartiallyExpanded stays false so the sheet opens at roughly half the screen and the drag
    // to full height is available rather than being the only state.
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    var query by remember { mutableStateOf("") }

    // Built once per opening. Offsets move with the seasons, so reading them at open time is the
    // honest choice, and the sheet is too short-lived for one to drift while it is on screen.
    val options = remember { timeZoneOptions() }
    val deviceZoneId = remember { TimeZone.currentSystemDefault().id }
    val deviceOption = remember(options, deviceZoneId) { options.firstOrNull { it.id == deviceZoneId } }
    val matches = remember(options, query) { searchTimeZones(options, query) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = RemnaColors.Background,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).navigationBarsPadding(),
        ) {
            Text(
                text = stringResource(R.string.timezone_title),
                style = RemnaTextStyles.ScreenTitle,
                color = RemnaColors.Heading,
            )
            RemnaFormField(
                label = stringResource(R.string.timezone_search),
                value = query,
                onValueChange = { query = it },
                placeholder = stringResource(R.string.timezone_search),
            )

            if (matches.isEmpty()) {
                Text(
                    text = stringResource(R.string.timezone_no_match),
                    style = RemnaTextStyles.Body,
                    color = RemnaColors.Muted,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    // The phone's own zone, shown only when nothing has been typed: once the user is
                    // searching, a pinned row that ignores the query is noise.
                    if (deviceOption != null && query.isBlank()) {
                        item { SheetSectionLabel(R.string.timezone_section_device) }
                        item {
                            TimeZoneRow(deviceOption, deviceOption.id == selectedId) { onChosen(deviceOption.id) }
                        }
                        item { SheetSectionLabel(R.string.timezone_section_all) }
                    }
                    items(matches, key = { it.id }) { option ->
                        TimeZoneRow(option, option.id == selectedId) { onChosen(option.id) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetSectionLabel(labelRes: Int) {
    RemnaSectionLabel(text = stringResource(labelRes), modifier = Modifier.padding(top = 10.dp, bottom = 2.dp))
}

@Composable
private fun TimeZoneRow(option: TimeZoneOption, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .background(if (selected) RemnaColors.PrimarySoft else RemnaColors.Background)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
    ) {
        Text(
            text = option.displayName,
            style = RemnaTextStyles.FieldValue,
            color = if (selected) RemnaColors.OnPrimarySoft else RemnaColors.Heading,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = option.offsetLabel,
            style = RemnaTextStyles.RowSubtitle,
            color = if (selected) RemnaColors.OnPrimarySoft else RemnaColors.Muted,
        )
    }
}
