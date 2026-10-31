package com.dong.remna.core.datastore.di

import com.dong.remna.core.datastore.WordExportPreferencesDataStore
import com.dong.remna.core.domain.vocabulary.WordExportPreferences
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class WordExportModule {
    @Binds
    abstract fun bindsWordExportPreferences(impl: WordExportPreferencesDataStore): WordExportPreferences
}
