package com.dong.remna.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation3.runtime.NavKey
import com.dong.remna.core.domain.analytics.AnalyticsEvent
import com.dong.remna.core.domain.analytics.AnalyticsScreen
import com.dong.remna.core.domain.analytics.AnalyticsTracker
import com.dong.remna.core.domain.analytics.track
import com.dong.remna.feature.auth.ui.navigation.AuthCode
import com.dong.remna.feature.auth.ui.navigation.AuthGoogle
import com.dong.remna.feature.auth.ui.navigation.AuthNewPassword
import com.dong.remna.feature.auth.ui.navigation.AuthPassword
import com.dong.remna.feature.auth.ui.navigation.AuthSignUp
import com.dong.remna.feature.auth.ui.navigation.AuthWelcome
import com.dong.remna.feature.draft.ui.navigation.ChooseWord
import com.dong.remna.feature.draft.ui.navigation.Draft
import com.dong.remna.feature.draft.ui.navigation.ReviewContact
import com.dong.remna.feature.draft.ui.navigation.ReviewNote
import com.dong.remna.feature.draft.ui.navigation.ReviewPlace
import com.dong.remna.feature.draft.ui.navigation.ReviewReminder
import com.dong.remna.feature.draft.ui.navigation.ReviewTask
import com.dong.remna.feature.draft.ui.navigation.ReviewWord
import com.dong.remna.feature.draft.ui.navigation.SwitchKind
import com.dong.remna.feature.intake.ui.navigation.Preview
import com.dong.remna.feature.library.ui.navigation.CalendarItemDetail
import com.dong.remna.feature.library.ui.navigation.ContactItemDetail
import com.dong.remna.feature.library.ui.navigation.Home
import com.dong.remna.feature.library.ui.navigation.Library
import com.dong.remna.feature.library.ui.navigation.NoteItemDetail
import com.dong.remna.feature.library.ui.navigation.PlaceItemDetail
import com.dong.remna.feature.library.ui.navigation.ReminderItemDetail
import com.dong.remna.feature.library.ui.navigation.TaskItemDetail
import com.dong.remna.feature.library.ui.navigation.VocabularyItemDetail
import com.dong.remna.feature.onboarding.ui.navigation.SamplePicker
import com.dong.remna.feature.onboarding.ui.navigation.ShareGuide
import com.dong.remna.feature.profile.ui.navigation.Feedback
import com.dong.remna.feature.profile.ui.navigation.Profile
import com.dong.remna.feature.profile.ui.navigation.UserSettings
import com.dong.remna.feature.subscription.ui.navigation.Paywall
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.awaitCancellation
import javax.inject.Inject

internal fun NavKey.analyticsScreen(): AnalyticsScreen? = when (this) {
    is AuthWelcome -> AnalyticsScreen.AuthWelcome
    is AuthPassword -> AnalyticsScreen.AuthPassword
    is AuthSignUp -> AnalyticsScreen.AuthSignUp
    is AuthGoogle -> AnalyticsScreen.AuthGoogle
    is AuthCode -> AnalyticsScreen.AuthCode
    is AuthNewPassword -> AnalyticsScreen.AuthNewPassword
    is Home -> AnalyticsScreen.Home
    is Library -> AnalyticsScreen.Library
    is CalendarItemDetail -> AnalyticsScreen.CalendarItemDetail
    is VocabularyItemDetail -> AnalyticsScreen.VocabularyItemDetail
    is PlaceItemDetail -> AnalyticsScreen.PlaceItemDetail
    is ContactItemDetail -> AnalyticsScreen.ContactItemDetail
    is TaskItemDetail -> AnalyticsScreen.TaskItemDetail
    is ReminderItemDetail -> AnalyticsScreen.ReminderItemDetail
    is NoteItemDetail -> AnalyticsScreen.NoteItemDetail
    is Preview -> AnalyticsScreen.Preview
    is Draft -> AnalyticsScreen.Draft
    is ChooseWord -> AnalyticsScreen.ChooseWord
    is ReviewWord -> AnalyticsScreen.ReviewWord
    is ReviewPlace -> AnalyticsScreen.ReviewPlace
    is ReviewContact -> AnalyticsScreen.ReviewContact
    is ReviewTask -> AnalyticsScreen.ReviewTask
    is ReviewReminder -> AnalyticsScreen.ReviewReminder
    is ReviewNote -> AnalyticsScreen.ReviewNote
    is SwitchKind -> AnalyticsScreen.SwitchKind
    is SamplePicker -> AnalyticsScreen.SamplePicker
    is ShareGuide -> AnalyticsScreen.ShareGuide
    is Profile -> AnalyticsScreen.Profile
    is UserSettings -> AnalyticsScreen.UserSettings
    is Feedback -> AnalyticsScreen.Feedback
    is Paywall -> AnalyticsScreen.Paywall
    else -> null
}

@HiltViewModel
class AnalyticsScreenViewModel @Inject constructor(private val analytics: AnalyticsTracker) : ViewModel() {
    private var lastScreen: AnalyticsScreen? = null

    fun screen(screen: AnalyticsScreen) {
        if (lastScreen == screen) return
        lastScreen = screen
        analytics.track(AnalyticsEvent.screen(screen))
    }
}

@Composable
internal fun TrackScreen(screen: AnalyticsScreen?, viewModel: AnalyticsScreenViewModel = hiltViewModel()) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(screen, lifecycle) {
        if (screen != null) lifecycle.trackScreenWhenResumed(screen, viewModel)
    }
}

/** Firebase rejects screen_view in the background, including while a permission dialog covers us. */
internal suspend fun Lifecycle.trackScreenWhenResumed(screen: AnalyticsScreen, viewModel: AnalyticsScreenViewModel) {
    repeatOnLifecycle(Lifecycle.State.RESUMED) {
        viewModel.screen(screen)
        awaitCancellation()
    }
}
