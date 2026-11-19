package com.dong.remna.core.domain.language

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageTest {
    @Test
    fun `the first supported language in the list wins`() {
        assertEquals(AppLanguage.Vietnamese, AppLanguage.firstSupported(listOf("fr", "vi", "en")))
        assertEquals(AppLanguage.English, AppLanguage.firstSupported(listOf("de", "en", "vi")))
    }

    @Test
    fun `a list with no supported language gives English`() {
        assertEquals(AppLanguage.English, AppLanguage.firstSupported(listOf("fr", null)))
        assertEquals(AppLanguage.English, AppLanguage.firstSupported(emptyList()))
    }

    @Test
    fun `a single code maps to its language`() {
        assertEquals(AppLanguage.Vietnamese, AppLanguage.fromLanguageCode("vi"))
        assertEquals(AppLanguage.English, AppLanguage.fromLanguageCode("ja"))
    }
}
