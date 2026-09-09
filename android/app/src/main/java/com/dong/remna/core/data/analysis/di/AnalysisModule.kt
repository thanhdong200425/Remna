package com.dong.remna.core.data.analysis.di

import com.dong.remna.core.data.analysis.AndroidScreenshotCache
import com.dong.remna.core.data.analysis.DefaultAnalysisFlowRepository
import com.dong.remna.core.data.analysis.ScreenshotCache
import com.dong.remna.core.domain.analysis.AnalysisFlowRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Interfaces in `domain` and `data`, implementations in `data`, bound here.
 *
 * `@Binds` rather than `@Provides`: both implementations are constructor-injected, so Dagger needs
 * nothing but the type mapping and generates no factory body at all.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class AnalysisModule {

    @Binds
    @Singleton
    abstract fun bindsAnalysisFlowRepository(impl: DefaultAnalysisFlowRepository): AnalysisFlowRepository

    @Binds
    @Singleton
    abstract fun bindsScreenshotCache(impl: AndroidScreenshotCache): ScreenshotCache
}
