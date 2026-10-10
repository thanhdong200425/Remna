package com.dong.remna.core.data.library.di

import com.dong.remna.ApiBaseUrl
import com.dong.remna.core.data.library.DefaultSavedItemsRepository
import com.dong.remna.core.data.library.SavedItemMapper
import com.dong.remna.core.domain.library.SavedItemsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class LibraryModule {

    @Binds
    @Singleton
    abstract fun bindsSavedItemsRepository(impl: DefaultSavedItemsRepository): SavedItemsRepository

    companion object {
        /**
         * The mapper needs the base URL to turn a screenshot's relative path into a real one. It
         * takes the URL as a constructor value rather than reading [ApiBaseUrl] itself, so the
         * generated build constant stays in the DI graph and the mapper is testable off-device.
         */
        @Provides
        @Singleton
        fun providesSavedItemMapper(json: Json): SavedItemMapper = SavedItemMapper(ApiBaseUrl.VALUE, json)
    }
}
