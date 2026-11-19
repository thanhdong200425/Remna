package com.dong.remna.feature.onboarding.ui.intro

import androidx.lifecycle.ViewModel
import com.dong.remna.core.domain.language.AppLanguage
import com.dong.remna.core.domain.language.AppLanguageRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/**
 * The language button of the first intro page.
 *
 * It holds no state. The screen reads the current language from the configuration (see
 * `currentAppLanguage`), because the Activity is recreated after a change and this ViewModel is not.
 */
@HiltViewModel
class IntroViewModel @Inject constructor(private val languages: AppLanguageRepository) : ViewModel() {

    /** The language the user picked. The same language as now does nothing, so nothing is recreated. */
    fun pickLanguage(language: AppLanguage) {
        if (language != languages.current()) languages.set(language)
    }
}
