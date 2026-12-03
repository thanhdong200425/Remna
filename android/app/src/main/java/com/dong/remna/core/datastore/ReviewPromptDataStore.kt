package com.dong.remna.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.datastore.di.RemnaPreferencesStore
import com.dong.remna.core.domain.review.ReviewPromptStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [ReviewPromptStore] in the `remna_preferences` file. Like the onboarding progress, sign out does
 * not reset it: the popup is asked once per install, not once per account.
 */
@Singleton
class ReviewPromptDataStore
@Inject
constructor(
    @param:RemnaPreferencesStore private val dataStore: DataStore<Preferences>,
) : ReviewPromptStore {

    override val requested: Flow<Boolean> = dataStore.data.map { it[REQUESTED] == true }

    override suspend fun markRequested(): AppResult<Unit> = dataStoreResultOf {
        dataStore.edit { it[REQUESTED] = true }
    }

    private companion object {
        val REQUESTED = booleanPreferencesKey("in_app_review_requested")
    }
}
