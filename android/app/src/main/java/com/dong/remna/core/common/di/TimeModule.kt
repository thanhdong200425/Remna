package com.dong.remna.core.common.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Singleton

/**
 * The app's source of "now", and its zone.
 *
 * Injected for the same reason dispatchers are: anything that reads the wall clock directly is
 * untestable, and Remna is full of date arithmetic whose behaviour on a month or year boundary is
 * worth asserting. It also feeds the `context` object every analyze request carries
 * (`{now, timeZone, locale}`), so "now" has to be one value the whole app agrees on. A test
 * substitutes `Clock.fixed(...)`.
 *
 * `java.time` is used directly rather than desugared: minSdk is 26.
 */
@Module
@InstallIn(SingletonComponent::class)
object TimeModule {
    @Provides
    @Singleton
    fun providesClock(): Clock = Clock.systemDefaultZone()
}
