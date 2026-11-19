package com.dong.remna.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.dong.remna.R
import com.dong.remna.core.domain.language.AppLanguage

/**
 * The language the screen shows now, read from the configuration.
 *
 * A screen reads it here and not from a ViewModel. A change of language recreates the Activity,
 * but a ViewModel lives on after that, so a value it read before can be old. The configuration
 * is always the new one.
 */
@Composable
@ReadOnlyComposable
fun currentAppLanguage(): AppLanguage {
    val locales = LocalConfiguration.current.locales
    return AppLanguage.firstSupported((0 until locales.size()).map { locales[it]?.language })
}

/** "English" or "Tiếng Việt": each name in its own language, whatever the app language is. */
@Composable
@ReadOnlyComposable
fun appLanguageName(language: AppLanguage): String = stringResource(
    when (language) {
        AppLanguage.English -> R.string.language_name_english
        AppLanguage.Vietnamese -> R.string.language_name_vietnamese
    },
)
