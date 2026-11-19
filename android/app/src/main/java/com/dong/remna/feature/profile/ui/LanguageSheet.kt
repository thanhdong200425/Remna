package com.dong.remna.feature.profile.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dong.remna.R
import com.dong.remna.core.designsystem.components.RemnaIcon
import com.dong.remna.core.designsystem.components.RemnaIconName
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaSpacing
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.language.AppLanguage
import com.dong.remna.core.ui.appLanguageName

/**
 * The two app languages, from the Language row of Profile. Same form as the Anki deck sheet.
 *
 * A pick of the other language recreates the Activity, so the sheet closes with it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LanguageSheet(current: AppLanguage, onPick: (AppLanguage) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = RemnaColors.Background) {
        LanguageList(
            current = current,
            onPick = { language ->
                onDismiss()
                onPick(language)
            },
        )
    }
}

/** The content of the sheet, on its own so a test and a preview can show it without a sheet. */
@Composable
internal fun LanguageList(current: AppLanguage, onPick: (AppLanguage) -> Unit, modifier: Modifier = Modifier) {
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 16.dp)
            .navigationBarsPadding(),
    ) {
        Text(
            text = stringResource(R.string.language_sheet_title),
            style = RemnaTextStyles.ScreenTitle,
            color = RemnaColors.Heading,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        AppLanguage.entries.forEach { language ->
            val isSelected = language == current
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(RemnaSpacing.Small),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clickable(role = Role.RadioButton) { onPick(language) }
                    .semantics { selected = isSelected }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = appLanguageName(language),
                    style = RemnaTextStyles.FieldValue,
                    color = if (isSelected) RemnaColors.PrimaryInk else RemnaColors.Heading,
                    modifier = Modifier.weight(1f),
                )
                if (isSelected) RemnaIcon(name = RemnaIconName.Check, size = 20.dp, tint = RemnaColors.PrimaryInk)
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
@Composable
private fun LanguageListPreview() {
    RemnaTheme { LanguageList(current = AppLanguage.Vietnamese, onPick = {}) }
}
