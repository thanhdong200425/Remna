package com.dong.remna.core.data.language

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.dong.remna.core.domain.analytics.AnalyticsTracker
import com.dong.remna.core.domain.language.AppLanguage
import com.dong.remna.core.domain.language.AppLanguageRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps the language in AppCompat, not in DataStore.
 *
 * Android 13+ stores the per-app language in the system, and the system app settings can change it
 * too. On Android 12 and older AppCompat stores it (`autoStoreLocales` in the manifest). So there
 * is one source of truth, and nothing here can get out of date.
 */
@Singleton
class AppCompatLanguageRepository @Inject constructor(private val analytics: AnalyticsTracker) :
    AppLanguageRepository {

    override fun current(): AppLanguage {
        val chosen = AppCompatDelegate.getApplicationLocales()
        val locales = if (chosen.isEmpty) LocaleListCompat.getAdjustedDefault() else chosen
        return AppLanguage.firstSupported((0 until locales.size()).map { locales[it]?.language })
    }

    override fun set(language: AppLanguage) {
        analytics.setAppLanguage(language.tag)
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language.tag))
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class LanguageModule {
    @Binds
    abstract fun appLanguage(implementation: AppCompatLanguageRepository): AppLanguageRepository
}
