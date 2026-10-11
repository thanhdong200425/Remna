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
 * Remna keeps the analysis flow in its own file, and device preferences in another.
 *
 * The flow is rewritten several times during a single analysis and is cleared the moment it
 * finishes. Preferences (the selected calendar, the device id, the encrypted auth session, the
 * onboarding progress) change for different reasons and far less often. Sharing a file would mean
 * every flow write also rewrote the session. `analysis_flow` is the file whose durability the
 * crash-safety invariant depends on.
 *
 * Both are excluded from backup — see `res/xml/backup_rules.xml`. The encrypted session would be
 * useless on another device anyway: the key that opens it never leaves this phone's Keystore.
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
