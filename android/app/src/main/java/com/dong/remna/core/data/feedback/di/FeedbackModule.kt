package com.dong.remna.core.data.feedback.di

import android.os.Build
import com.dong.remna.BuildConfig
import com.dong.remna.core.data.feedback.AppBuildInfo
import com.dong.remna.core.data.feedback.DefaultFeedbackRepository
import com.dong.remna.core.domain.feedback.FeedbackRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class FeedbackModule {

    @Binds
    @Singleton
    abstract fun bindsFeedbackRepository(impl: DefaultFeedbackRepository): FeedbackRepository

    companion object {
        /** "1.0 (1)" and "Android 16". Read here, so the repository has no Android import. */
        @Provides
        @Singleton
        fun providesAppBuildInfo(): AppBuildInfo = AppBuildInfo(
            appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            osVersion = "Android ${Build.VERSION.RELEASE}",
        )
    }
}
