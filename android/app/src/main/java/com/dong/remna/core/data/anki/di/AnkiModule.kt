package com.dong.remna.core.data.anki.di

import com.dong.remna.core.data.anki.ContentProviderAnkiDroid
import com.dong.remna.core.data.anki.InMemoryAnkiAutoSend
import com.dong.remna.core.datastore.AnkiPreferencesDataStore
import com.dong.remna.core.domain.anki.AnkiAutoSend
import com.dong.remna.core.domain.anki.AnkiDroid
import com.dong.remna.core.domain.anki.AnkiPreferences
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AnkiModule {

    @Binds
    @Singleton
    abstract fun bindsAnkiDroid(impl: ContentProviderAnkiDroid): AnkiDroid

    @Binds
    @Singleton
    abstract fun bindsAnkiPreferences(impl: AnkiPreferencesDataStore): AnkiPreferences

    @Binds
    @Singleton
    abstract fun bindsAnkiAutoSend(impl: InMemoryAnkiAutoSend): AnkiAutoSend
}
