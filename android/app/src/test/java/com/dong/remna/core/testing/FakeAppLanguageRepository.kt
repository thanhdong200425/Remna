package com.dong.remna.core.testing

import com.dong.remna.core.domain.language.AppLanguage
import com.dong.remna.core.domain.language.AppLanguageRepository

/** The app language in memory. [setCalls] lists every language a test caused to be saved. */
class FakeAppLanguageRepository(var language: AppLanguage = AppLanguage.English) : AppLanguageRepository {
    val setCalls = mutableListOf<AppLanguage>()

    override fun current(): AppLanguage = language

    override fun set(language: AppLanguage) {
        setCalls += language
        this.language = language
    }
}
