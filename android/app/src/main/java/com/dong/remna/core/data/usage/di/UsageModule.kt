package com.dong.remna.core.data.usage.di

import com.dong.remna.core.data.usage.DefaultUsageRepository
import com.dong.remna.core.domain.usage.UsageRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class UsageModule {

    @Binds
    @Singleton
    abstract fun bindsUsageRepository(impl: DefaultUsageRepository): UsageRepository
}
