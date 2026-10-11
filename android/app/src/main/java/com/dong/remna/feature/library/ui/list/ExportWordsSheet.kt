package com.dong.remna.feature.library.ui.list

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dong.remna.R
import com.dong.remna.core.common.MAX_EXPORT_CHARS
import com.dong.remna.core.designsystem.components.RemnaActionRow
import com.dong.remna.core.designsystem.components.RemnaButton
import com.dong.remna.core.designsystem.components.RemnaButtonVariant
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Every saved word as tab-separated text, to copy or to share. New in step 2.
 *
 * Remnas is a middle app: the words are the user's, and this is how they reach an app Remnas has no
 * direct way into. Quizlet has no public API and imports only by paste.
 *
 * @param text the export, built by `LibraryViewModel.exportText()` when the sheet opens.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExportWordsSheet(wordCount: Int, text: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val clipLabel = stringResource(R.string.export_clip_label)
    val copied = pluralStringResource(R.plurals.export_copied, wordCount, wordCount)
    var failed by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = RemnaColors.Background) {
        ExportWordsContent(
            wordCount = wordCount,
            // Also after a refused copy or share: Android can refuse a text below the limit when
            // the app sends other large data at the same moment.
            tooLong = text.length > MAX_EXPORT_CHARS || failed,
            onCopy = {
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
            onShare = { if (context.shareText(text)) onDismiss() else failed = true },
        )
    }
}

/** The content of the sheet, on its own so a test and a preview can show it without a sheet. */
@Composable
internal fun ExportWordsContent(
    wordCount: Int,
    tooLong: Boolean,
    onCopy: () -> Unit = {},
    onShare: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 20.dp)
            .navigationBarsPadding(),
    ) {
        Text(
            text = pluralStringResource(R.plurals.export_title, wordCount, wordCount),
            style = RemnaTextStyles.ScreenTitle,
            color = RemnaColors.Heading,
        )
        Text(
            text = stringResource(R.string.export_body),
            style = RemnaTextStyles.Body,
            color = RemnaColors.Body,
        )
        if (tooLong) {
            Text(
                text = stringResource(R.string.export_too_long),
                style = RemnaTextStyles.Body,
                color = RemnaColors.Error,
            )
        }
        RemnaActionRow(modifier = Modifier.padding(top = 4.dp)) {
            RemnaButton(
                label = stringResource(R.string.export_copy),
                onClick = onCopy,
                enabled = !tooLong,
                modifier = Modifier.weight(1f),
            )
            RemnaButton(
                label = stringResource(R.string.export_share),
                onClick = onShare,
                variant = RemnaButtonVariant.Outlined,
                enabled = !tooLong,
                modifier = Modifier.weight(1f),
            )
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
    RemnaTheme { ExportWordsContent(wordCount = 12, tooLong = false) }
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
@Composable
private fun ExportWordsContentTooLongPreview() {
    RemnaTheme { ExportWordsContent(wordCount = 1_840, tooLong = true) }
}
