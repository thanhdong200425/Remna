package com.dong.remna.feature.profile.ui

import com.dong.remna.core.domain.language.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Test

/** The legal pages open in the language of the app. */
class ProfileLinksTest {

    @Test
    fun `an English app opens the English pages`() {
        assertEquals("https://remnas.app/privacy/", privacyUrl(AppLanguage.English))
        assertEquals("https://remnas.app/terms/", termsUrl(AppLanguage.English))
    }

    @Test
    fun `a Vietnamese app opens the pages under vi`() {
        assertEquals("https://remnas.app/vi/privacy/", privacyUrl(AppLanguage.Vietnamese))
        assertEquals("https://remnas.app/vi/terms/", termsUrl(AppLanguage.Vietnamese))
    }
}
