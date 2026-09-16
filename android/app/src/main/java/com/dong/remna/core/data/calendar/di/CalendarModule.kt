package com.dong.remna.core.data.calendar.di

import com.dong.remna.core.data.calendar.AndroidCalendars
import com.dong.remna.core.data.calendar.CalendarContractCalendars
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class CalendarModule {

    @Binds
    @Singleton
    abstract fun bindsAndroidCalendars(impl: CalendarContractCalendars): AndroidCalendars
}
