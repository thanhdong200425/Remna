package com.dong.remna.core.data.onboarding.di

import com.dong.remna.core.data.onboarding.AndroidSampleScreenshots
import com.dong.remna.core.domain.onboarding.SampleScreenshots
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SampleScreenshotsModule {

    @Binds
    @Singleton
    abstract fun bindsSampleScreenshots(impl: AndroidSampleScreenshots): SampleScreenshots
}
