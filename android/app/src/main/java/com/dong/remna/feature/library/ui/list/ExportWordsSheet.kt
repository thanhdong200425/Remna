package com.dong.remna.feature.library.ui.list

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dong.remna.R
import com.dong.remna.core.common.MAX_EXPORT_CHARS
import com.dong.remna.core.common.wordsAsSeparatedText
import com.dong.remna.core.designsystem.components.RemnaActionRow
import com.dong.remna.core.designsystem.components.RemnaButton
import com.dong.remna.core.designsystem.components.RemnaButtonVariant
import com.dong.remna.core.designsystem.components.RemnaChip
import com.dong.remna.core.designsystem.components.RemnaFormField
import com.dong.remna.core.designsystem.components.RemnaSectionLabel
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.domain.vocabulary.WordExportFormat
import com.dong.remna.core.domain.vocabulary.WordExportSeparator
import com.dong.remna.feature.library.ui.SavedItemPreviews
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Preview and export the same snapshot, with device-local format preferences. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExportWordsSheet(
    words: List<SavedItem.Word>,
    onDismiss: () -> Unit,
    viewModel: ExportWordsViewModel = hiltViewModel(),
) {
    val format by viewModel.format.collectAsStateWithLifecycle()
    val settingsFailed by viewModel.settingsFailed.collectAsStateWithLifecycle()
    val initialFormat = format ?: return
    val wordCount = words.size
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val clipLabel = stringResource(R.string.export_clip_label)
    val copied = pluralStringResource(R.plurals.export_copied, wordCount, wordCount)
    var failed by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = RemnaColors.Background,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        ExportWordsContent(
            words = words,
            initialFormat = initialFormat,
            onFormatChange = {
                failed = false
                viewModel.saveFormat(it)
            },
            settingsFailed = settingsFailed,
            // Also after a refused copy or share: Android can refuse a text below the limit when
            // the app sends other large data at the same moment.
            tooLong = failed,
            onCopy = { text ->
                scope.launch {
                    try {
                        clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(clipLabel, text)))
                        // Android 13 and later show their own "copied" notice. A second one from the
                        // app would cover it.
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                            Toast.makeText(context, copied, Toast.LENGTH_SHORT).show()
                        }
                        onDismiss()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        failed = true
                    }
                }
            },
            onShare = { text -> if (context.shareText(text)) onDismiss() else failed = true },
        )
    }
}

/** Owns edits for this opening; only valid formats are remembered on the device. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExportWordsContent(
    words: List<SavedItem.Word>,
    tooLong: Boolean = false,
    initialFormat: WordExportFormat = WordExportFormat(),
    settingsFailed: Boolean = false,
    onFormatChange: (WordExportFormat) -> Unit = {},
    onCopy: (String) -> Unit = {},
    onShare: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var separator by rememberSaveable { mutableStateOf(initialFormat.separator) }
    var custom by rememberSaveable { mutableStateOf(initialFormat.custom) }
    val format = WordExportFormat(separator, custom)
    val text = remember(words, format) {
        if (format.valid) wordsAsSeparatedText(words, format.value) else ""
    }
    val exceedsLimit = tooLong || text.length > MAX_EXPORT_CHARS
    // Android's text layout can render tabs with no visible advance. Reserve a visible gap while
    // retaining the actual tab as the annotation's alternate text, including for accessibility.
    val preview = remember(text) {
        buildAnnotatedString {
            text.forEach { character ->
                if (character == '\t') appendInlineContent("export-tab", "\t") else append(character)
            }
        }
    }
    val inlineContent = remember {
        mapOf(
            "export-tab" to InlineTextContent(
                Placeholder(24.sp, 1.em, PlaceholderVerticalAlign.TextCenter),
            ) {},
        )
    }
    fun update(next: WordExportFormat) {
        separator = next.separator
        custom = next.custom
        if (next.valid) onFormatChange(next)
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .heightIn(max = maxHeight)
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
                .navigationBarsPadding(),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = pluralStringResource(R.plurals.export_title, words.size, words.size),
                    style = RemnaTextStyles.ScreenTitle,
                    color = RemnaColors.Heading,
                )
                Text(
                    text = stringResource(R.string.export_body),
                    style = RemnaTextStyles.Body,
                    color = RemnaColors.Body,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RemnaSectionLabel(stringResource(R.string.export_separator))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WordExportSeparator.entries.forEach { option ->
                            RemnaChip(
                                label = stringResource(
                                    when (option) {
                                        WordExportSeparator.Tab -> R.string.export_tab
                                        WordExportSeparator.Comma -> R.string.export_comma
                                        WordExportSeparator.Custom -> R.string.export_custom
                                    },
                                ),
                                selected = separator == option,
                                onClick = { update(format.copy(separator = option)) },
                            )
                        }
                    }
                }
                if (separator == WordExportSeparator.Custom) {
                    RemnaFormField(
                        label = stringResource(R.string.export_custom_separator),
                        value = custom,
                        onValueChange = { update(format.copy(custom = it)) },
                        error = if (format.valid) null else stringResource(R.string.export_custom_error),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        RemnaSectionLabel(stringResource(R.string.export_preview))
                        Text(
                            text = pluralStringResource(R.plurals.export_word_count, words.size, words.size),
                            style = RemnaTextStyles.FieldNote,
                            color = RemnaColors.Muted,
                        )
                    }
                    SelectionContainer {
                        Text(
                            text = preview,
                            inlineContent = inlineContent,
                            style = RemnaTextStyles.ItemBody,
                            color = RemnaColors.Body,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 220.dp)
                                .clip(RemnaRadii.FieldShape)
                                .background(RemnaColors.Card)
                                .border(1.dp, RemnaColors.Outline, RemnaRadii.FieldShape)
                                .verticalScroll(rememberScrollState())
                                .padding(14.dp)
                                .testTag("export_preview"),
                        )
                    }
                }
                if (exceedsLimit || settingsFailed) {
                    Text(
                        text = stringResource(
                            if (exceedsLimit) R.string.export_too_long else R.string.export_settings_failed,
                        ),
                        style = RemnaTextStyles.Body,
                        color = RemnaColors.Error,
                    )
                }
            }
            RemnaActionRow {
                RemnaButton(
                    label = stringResource(R.string.export_copy),
                    onClick = { onCopy(text) },
                    enabled = format.valid && !exceedsLimit,
                    modifier = Modifier.weight(1f),
                )
                RemnaButton(
                    label = stringResource(R.string.export_share),
                    onClick = { onShare(text) },
                    variant = RemnaButtonVariant.Outlined,
                    enabled = format.valid && !exceedsLimit,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** False when Android refused the share, for example because the text is too large for it. */
private fun Context.shareText(text: String): Boolean = try {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    startActivity(Intent.createChooser(send, null))
    true
} catch (_: Exception) {
    false
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
@Composable
private fun ExportWordsContentPreview() {
    RemnaTheme { ExportWordsContent(words = listOf(SavedItemPreviews.word)) }
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
@Composable
private fun ExportWordsContentTooLongPreview() {
    RemnaTheme { ExportWordsContent(words = listOf(SavedItemPreviews.word), tooLong = true) }
}
