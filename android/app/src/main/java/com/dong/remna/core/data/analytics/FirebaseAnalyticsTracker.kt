package com.dong.remna.core.data.analytics

import android.content.Context
import android.os.Bundle
import com.dong.remna.BuildConfig
import com.dong.remna.core.domain.analytics.AnalyticsEvent
import com.dong.remna.core.domain.analytics.AnalyticsTracker
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseAnalyticsTracker @Inject constructor(@param:ApplicationContext private val context: Context) :
    AnalyticsTracker {
    private val firebase by lazy {
        if (!BuildConfig.ANALYTICS_ENABLED ||
            FirebaseApp.getApps(context).isEmpty()
        ) {
            null
        } else {
            FirebaseAnalytics.getInstance(context)
        }
    }

    override fun log(event: AnalyticsEvent) {
        val sdk = firebase ?: return
        val parameters = Bundle().apply { event.parameters.forEach { (key, value) -> putString(key, value) } }
        sdk.logEvent(event.name, parameters)
    }

    override fun setAppLanguage(tag: String) {
        firebase?.setUserProperty(APP_LANGUAGE_PROPERTY, tag)
    }

    private companion object {
        /** A user-scoped custom dimension in GA4. See docs/firebase-analytics.md. */
        const val APP_LANGUAGE_PROPERTY = "app_language"
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class AnalyticsModule {
    @Binds
    abstract fun analytics(implementation: FirebaseAnalyticsTracker): AnalyticsTracker
}
