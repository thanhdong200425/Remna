package com.dong.remna.core.datastore.di

import com.dong.remna.core.datastore.AcquisitionNoteDataStore
import com.dong.remna.core.datastore.OnboardingDataStore
import com.dong.remna.core.domain.onboarding.AcquisitionNoteStore
import com.dong.remna.core.domain.onboarding.OnboardingRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** A module of its own for the same reason as [SelectedCalendarModule]: `@Binds` cannot sit beside `@Provides`. */
@Module
@InstallIn(SingletonComponent::class)
abstract class OnboardingModule {

    @Binds
    @Singleton
    abstract fun bindsOnboardingRepository(impl: OnboardingDataStore): OnboardingRepository

    @Binds
    @Singleton
    abstract fun bindsAcquisitionNoteStore(impl: AcquisitionNoteDataStore): AcquisitionNoteStore
}
