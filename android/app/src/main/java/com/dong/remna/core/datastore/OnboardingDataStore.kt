package com.dong.remna.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.datastore.di.RemnaPreferencesStore
import com.dong.remna.core.domain.analytics.AnalyticsEvent
import com.dong.remna.core.domain.analytics.AnalyticsTracker
import com.dong.remna.core.domain.analytics.track
import com.dong.remna.core.domain.onboarding.OnboardingMilestone
import com.dong.remna.core.domain.onboarding.OnboardingProgress
import com.dong.remna.core.domain.onboarding.OnboardingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Onboarding progress, as one boolean key per [OnboardingMilestone].
 *
 * It shares the preferences file with the selected calendar id, the device id and the auth
 * session. All are small device settings that change rarely, and none is part of the crash-safe
 * analysis flow, which keeps its own file.
 *
 * Sign out does not delete these keys. The progress is saved once per install (see
 * [OnboardingRepository]).
 *
 * One key per milestone, not one JSON value: each write sets a single key, so two screens marking
 * different milestones at the same moment cannot overwrite each other.
 */
@Singleton
class OnboardingDataStore
@Inject
constructor(
    @param:RemnaPreferencesStore private val dataStore: DataStore<Preferences>,
    private val analytics: AnalyticsTracker = AnalyticsTracker.None,
) : OnboardingRepository {

    override val progress: Flow<OnboardingProgress> = dataStore.data.map { preferences ->
        OnboardingProgress(
            reached = OnboardingMilestone.entries.filterTo(mutableSetOf()) { preferences[keyOf(it)] == true },
        )
    }

    override suspend fun mark(milestone: OnboardingMilestone): AppResult<Unit> = dataStoreResultOf {
        var newlyReached = false
        dataStore.edit { preferences ->
            val key = keyOf(milestone)
            newlyReached = preferences[key] != true
            preferences[key] = true
        }
        // Only after the write succeeds. DataStore serializes concurrent marks of the same flag.
        if (newlyReached) analytics.track(AnalyticsEvent.milestone(milestone))
    }

    private companion object {
        /**
         * Written out by hand, not built from the enum name. The names are stored on disk, so
         * renaming an enum value must not reset what users have already done.
         */
        fun keyOf(milestone: OnboardingMilestone): Preferences.Key<Boolean> = booleanPreferencesKey(
            when (milestone) {
                OnboardingMilestone.IntroSeen -> "onboarding_intro_seen"
                OnboardingMilestone.SamplePickerDone -> "onboarding_sample_picker_done"
                OnboardingMilestone.SampleTried -> "onboarding_sample_tried"
                OnboardingMilestone.ShareGuideSeen -> "onboarding_share_guide_seen"
                OnboardingMilestone.SharedFromAnotherApp -> "onboarding_shared_from_another_app"
                OnboardingMilestone.SavedOwnItem -> "onboarding_saved_own_item"
                OnboardingMilestone.ChecklistHidden -> "onboarding_checklist_hidden"
                OnboardingMilestone.AcquisitionAsked -> "onboarding_acquisition_asked"
            },
        )
    }
}
