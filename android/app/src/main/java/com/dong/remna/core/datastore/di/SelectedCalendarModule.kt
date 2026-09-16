package com.dong.remna.core.datastore.di

import com.dong.remna.core.datastore.SelectedCalendarDataStore
import com.dong.remna.core.datastore.SelectedCalendarStore
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Its own module rather than a method on [DataStoreModule], which provides `DataStore<Preferences>`
 * instances with `@Provides` and cannot hold an abstract `@Binds` alongside them.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class SelectedCalendarModule {

    @Binds
    @Singleton
    abstract fun bindsSelectedCalendarStore(impl: SelectedCalendarDataStore): SelectedCalendarStore
}
