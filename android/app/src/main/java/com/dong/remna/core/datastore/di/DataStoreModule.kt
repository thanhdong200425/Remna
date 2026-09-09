package com.dong.remna.core.datastore.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.dong.remna.core.common.Dispatcher
import com.dong.remna.core.common.RemnaDispatcher
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

/**
 * Remna keeps exactly two things on disk, and they get a file each.
 *
 * They are separate because they change at completely different rates and for different reasons:
 * the flow is rewritten several times during a single analysis and is cleared the moment it
 * finishes, while the selected calendar is written once and then read on every confirm. Sharing a
 * file would mean every flow write also rewrote the calendar id, and `analysis_flow` is the file
 * whose durability the crash-safety invariant depends on.
 *
 * Both are excluded from backup — see `res/xml/backup_rules.xml`.
 */
@Module
@InstallIn(SingletonComponent::class)
object DataStoreModule {
    @Provides
    @Singleton
    @AnalysisFlowStore
    fun providesAnalysisFlowDataStore(
        @ApplicationContext context: Context,
        @Dispatcher(RemnaDispatcher.IO) ioDispatcher: CoroutineDispatcher,
    ): DataStore<Preferences> = PreferenceDataStoreFactory.create(
        scope = CoroutineScope(SupervisorJob() + ioDispatcher),
        produceFile = { context.preferencesDataStoreFile("analysis_flow") },
    )

    @Provides
    @Singleton
    @RemnaPreferencesStore
    fun providesPreferencesDataStore(
        @ApplicationContext context: Context,
        @Dispatcher(RemnaDispatcher.IO) ioDispatcher: CoroutineDispatcher,
    ): DataStore<Preferences> = PreferenceDataStoreFactory.create(
        scope = CoroutineScope(SupervisorJob() + ioDispatcher),
        produceFile = { context.preferencesDataStoreFile("remna_preferences") },
    )
}
