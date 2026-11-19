package com.dong.remna.feature.onboarding.ui.intro

import com.dong.remna.core.domain.language.AppLanguage
import com.dong.remna.core.testing.FakeAppLanguageRepository
import org.junit.Assert.assertEquals
import org.junit.Test

class IntroViewModelTest {

    private val languages = FakeAppLanguageRepository(AppLanguage.English)
    private val viewModel = IntroViewModel(languages)

    @Test
    fun `a pick of the other language saves it`() {
        viewModel.pickLanguage(AppLanguage.Vietnamese)

        assertEquals(listOf(AppLanguage.Vietnamese), languages.setCalls)
    }

    /** Nothing is saved, so the app keeps following the device and nothing is recreated. */
    @Test
    fun `a pick of the current language does nothing`() {
        viewModel.pickLanguage(AppLanguage.English)

        assertEquals(emptyList<AppLanguage>(), languages.setCalls)
    }
}
