package com.dong.remna.core.datastore.di

import javax.inject.Qualifier

/** The in-flight analysis flow, in a file of its own. See [DataStoreModule] for why. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AnalysisFlowStore

/** Device-local preferences: the selected calendar, the device id, and the encrypted auth session. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class RemnaPreferencesStore
