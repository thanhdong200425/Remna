package com.dong.remna.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.dong.remna.R
import com.dong.remna.core.common.LibraryFilter
import com.dong.remna.core.designsystem.components.RemnaFloatingNavBar
import com.dong.remna.core.designsystem.components.RemnaNavTab
import com.dong.remna.core.designsystem.components.RemnaToastHost
import com.dong.remna.core.designsystem.components.RemnaToastMessage
import com.dong.remna.core.designsystem.components.RemnaToastTone
import com.dong.remna.core.designsystem.components.rememberRemnaToastState
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.analysis.ResumePoint
import com.dong.remna.core.domain.analysis.ScreenshotSource
import com.dong.remna.core.domain.auth.AuthNotice
import com.dong.remna.core.domain.onboarding.ChecklistStep
import com.dong.remna.core.domain.onboarding.OnboardingMilestone
import com.dong.remna.feature.draft.ui.FlowMaintenanceMessage
import com.dong.remna.feature.draft.ui.FlowMaintenanceViewModel
import com.dong.remna.feature.draft.ui.navigation.ChooseWord
import com.dong.remna.feature.draft.ui.navigation.Draft
import com.dong.remna.feature.draft.ui.navigation.ReviewContact
import com.dong.remna.feature.draft.ui.navigation.ReviewNote
import com.dong.remna.feature.draft.ui.navigation.ReviewPlace
import com.dong.remna.feature.draft.ui.navigation.ReviewReminder
import com.dong.remna.feature.draft.ui.navigation.ReviewTask
import com.dong.remna.feature.draft.ui.navigation.ReviewWord
import com.dong.remna.feature.draft.ui.navigation.SwitchKind
import com.dong.remna.feature.draft.ui.navigation.draftEntries
import com.dong.remna.feature.intake.ui.IntakeDialogs
import com.dong.remna.feature.intake.ui.IntakeEvent
import com.dong.remna.feature.intake.ui.IntakeViewModel
import com.dong.remna.feature.intake.ui.navigation.Preview
import com.dong.remna.feature.intake.ui.navigation.intakeEntries
import com.dong.remna.feature.intake.ui.rememberScreenshotPicker
import com.dong.remna.feature.library.ui.navigation.CalendarItemDetail
import com.dong.remna.feature.library.ui.navigation.Home
import com.dong.remna.feature.library.ui.navigation.Library
import com.dong.remna.feature.library.ui.navigation.destination
import com.dong.remna.feature.library.ui.navigation.libraryEntries
import com.dong.remna.feature.library.ui.navigation.savedItemDestination
import com.dong.remna.feature.onboarding.ui.OnboardingViewModel
import com.dong.remna.feature.onboarding.ui.navigation.DemoResult
import com.dong.remna.feature.onboarding.ui.navigation.SamplePicker
import com.dong.remna.feature.onboarding.ui.navigation.ShareGuide
import com.dong.remna.feature.onboarding.ui.navigation.onboardingEntries
import com.dong.remna.feature.profile.ui.navigation.Feedback
import com.dong.remna.feature.profile.ui.navigation.Profile
import com.dong.remna.feature.profile.ui.navigation.UserSettings
import com.dong.remna.feature.profile.ui.navigation.profileEntries
import com.dong.remna.feature.review.ReviewPromptViewModel
import com.dong.remna.feature.subscription.ui.ScanLimitCause
import com.dong.remna.feature.subscription.ui.ScanLimitSheet
import com.dong.remna.feature.subscription.ui.navigation.Paywall
import com.dong.remna.feature.subscription.ui.navigation.subscriptionEntries
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/**
 * The app's one back stack, and the one file allowed to know how features connect to each other.
 *
 * Every destination in PLAN.md's screen inventory is declared from M0, so a milestone that builds a
 * screen only has to replace its entry — no destination is introduced later, and none can go missing
 * at run time, because `entryProvider` fails on an unhandled key.
 *
 * This is the back stack of a signed-in user. [RemnaSessionGate] shows it only when a session
 * exists, and shows the intro or [AuthNavDisplay] when there is none.
 *
 * [Home] is always the root of the back stack. After the first sign-in on this install,
 * [SamplePicker] is on top of it, until the user picks a sample or skips. A share intent pushes
 * [Preview] on top of Home, and a start from the Share Sheet skips the sample picker: that user has
 * already found the main way into Remnas.
 *
 * Intake is hosted here rather than on a screen because a screenshot can arrive with no screen of
 * Remna's own on display — a cold start from the Share Sheet — and the question it may have to ask
 * (throw away the draft?) has to be answered before anything is discarded.
 *
 * The toast host lives here for a related reason: everything it reports happens as a screen is
 * being left. "Event saved to Personal" belongs to a draft screen that has already gone, so a host
 * owned by any one screen would be torn down before it could show anything. One toast at a time,
 * at the top centre below the status bar. A new message replaces the one on screen.
 *
 * The nav bar is drawn here too, once, above the screens (since 2026-10-13). A tap on a tab
 * animates the bar from the old tab to the new one, and that needs a bar that stays on screen
 * while the screen under it changes. See [TabNavBar].
 *
 * The limit sheet is here for the same reason as the intake dialogs: one host serves the two
 * screens that can use up the last scan, Preview and the kind switch. After a blocked switch the
 * switch screen has already gone when the sheet shows.
 *
 * @param sharedScreenshot the oldest unhandled Share Sheet payload, or null.
 * @param onSharedScreenshotHandled called once [sharedScreenshot] has been passed to intake, so the
 *   Activity can drop it and offer the next one.
 */
@Composable
fun RemnaNavDisplay(
    modifier: Modifier = Modifier,
    sharedScreenshot: ScreenshotSource? = null,
    onSharedScreenshotHandled: () -> Unit = {},
) {
    val onboardingViewModel: OnboardingViewModel = hiltViewModel()
    val progress by onboardingViewModel.progress.collectAsStateWithLifecycle()

    // Nothing but the page colour until the progress is read from disk, which takes a few
    // milliseconds. Starting on Home and pushing the sample picker later would flash Home at a
    // new user.
    val loaded = progress
    if (loaded == null) {
        Box(modifier = modifier.fillMaxSize().background(RemnaColors.Background))
        return
    }

    RemnaNavHost(
        startOnSamplePicker = !loaded.samplePickerDone && sharedScreenshot == null,
        onboardingViewModel = onboardingViewModel,
        sharedScreenshot = sharedScreenshot,
        onSharedScreenshotHandled = onSharedScreenshotHandled,
        modifier = modifier,
    )
}

/**
 * @param startOnSamplePicker read only on the first composition: it is the initial back stack.
 *   After a configuration change or a process death, the saved back stack wins.
 */
@Suppress("LongMethod")
@Composable
private fun RemnaNavHost(
    startOnSamplePicker: Boolean,
    onboardingViewModel: OnboardingViewModel,
    sharedScreenshot: ScreenshotSource?,
    onSharedScreenshotHandled: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // One call site for both cases, so a restored back stack is found under the same saveable key
    // whatever the value of startOnSamplePicker is after the restore.
    val initialStack: Array<NavKey> = if (startOnSamplePicker) arrayOf(Home, SamplePicker()) else arrayOf(Home)
    val backStack = rememberNavBackStack(*initialStack)
    TrackScreen(backStack.lastOrNull()?.analyticsScreen())

    // Scoped to the Activity, not to a nav entry: it outlives every screen it can be triggered from.
    val intakeViewModel: IntakeViewModel = hiltViewModel()
    val intakeState by intakeViewModel.uiState.collectAsStateWithLifecycle()
    val chooseScreenshot = rememberScreenshotPicker(onPicked = intakeViewModel::onScreenshotChosen)
    val maintenanceViewModel: FlowMaintenanceViewModel = hiltViewModel()
    val noticeViewModel: AuthNoticeViewModel = hiltViewModel()
    // Scoped to the Activity like the intake: the request keeps running after the save screen closes.
    val reviewPromptViewModel: ReviewPromptViewModel = hiltViewModel()
    val notice by noticeViewModel.notice.collectAsStateWithLifecycle()
    val toasts = rememberRemnaToastState()

    val eventSaved = stringResource(R.string.snackbar_event_saved)
    val alreadySaved = stringResource(R.string.snackbar_already_saved)
    val expiredWithEvent = stringResource(R.string.toast_draft_expired_with_event)
    val expiredEventLeft = stringResource(R.string.toast_draft_expired_event_left)
    val pendingEventSaved = stringResource(R.string.snackbar_pending_event_saved)
    val noEventFound = stringResource(R.string.switch_kind_not_found_calendar)
    val noWordFound = stringResource(R.string.switch_kind_not_found_vocabulary)
    val noPlaceFound = stringResource(R.string.switch_kind_not_found_place)
    val noContactFound = stringResource(R.string.switch_kind_not_found_contact)
    val noTaskFound = stringResource(R.string.switch_kind_not_found_task)
    val noReminderFound = stringResource(R.string.switch_kind_not_found_reminder)
    val noNoteFound = stringResource(R.string.switch_kind_not_found_note)
    val draftExpired = stringResource(R.string.switch_kind_expired)
    val nameSaved = stringResource(R.string.settings_name_saved)
    val feedbackSent = stringResource(R.string.feedback_sent)
    val proPurchased = stringResource(R.string.paywall_purchased)
    val accountCreated = stringResource(R.string.auth_account_created)

    val showToast: (String, RemnaToastTone) -> Unit = { text, tone ->
        toasts.show(RemnaToastMessage(text, tone))
    }

    // Not null while the limit sheet shows. Saved, so the sheet is still there after a rotation.
    var scanLimit by rememberSaveable { mutableStateOf<ScanLimitCause?>(null) }

    // Account created is set before the user, so it is already here when this display opens.
    // Consumed once it is on screen. Sign out and delete are for the Sign in screen.
    LaunchedEffect(notice) {
        if (notice == AuthNotice.AccountCreated) {
            showToast(accountCreated, RemnaToastTone.Success)
            noticeViewModel.consume(AuthNotice.AccountCreated)
        }
    }

    LaunchedEffect(maintenanceViewModel) {
        maintenanceViewModel.messages.collect { message ->
            when (message) {
                FlowMaintenanceMessage.OrphanedEventRemoved -> showToast(expiredWithEvent, RemnaToastTone.Info)
                FlowMaintenanceMessage.OrphanedEventLeft -> showToast(expiredEventLeft, RemnaToastTone.Info)
                FlowMaintenanceMessage.PendingEventSaved -> showToast(pendingEventSaved, RemnaToastTone.Success)
            }
        }
    }

    LaunchedEffect(sharedScreenshot) {
        val source = sharedScreenshot ?: return@LaunchedEffect
        onboardingViewModel.onShareReceived()
        intakeViewModel.onScreenshotShared(source)
        onSharedScreenshotHandled()
    }

    // Leaving the sample picker or the share guide counts as done, however the user leaves: the
    // button, the header, or the system Back. Recording it here covers system Back, which never
    // reaches the screens' own callbacks.
    val goBack: () -> Unit = {
        when (val top = backStack.lastOrNull()) {
            is SamplePicker -> if (!top.fromChecklist) {
                onboardingViewModel.mark(OnboardingMilestone.SamplePickerDone)
            }

            is ShareGuide -> onboardingViewModel.mark(OnboardingMilestone.ShareGuideSeen)

            else -> Unit
        }
        backStack.removeLastOrNull()
    }

    // A sample does not open the saved item. The demo goes on to the share guide, which says
    // whether the sample was saved.
    val finishSample: (Boolean, Int) -> Unit = { saved, demoSteps ->
        onboardingViewModel.mark(OnboardingMilestone.SampleTried)
        backStack.popToHome()
        backStack.add(ShareGuide(DemoResult(saved = saved, steps = demoSteps)))
    }

    LaunchedEffect(intakeViewModel) {
        intakeViewModel.events.collect { event ->
            when (event) {
                // Not `add`: a second share while Preview is showing must replace that Preview, or
                // Back would walk through screenshots the user has already replaced.
                IntakeEvent.OpenPreview -> backStack.replaceTop(Preview)
            }
        }
    }

    // The screens are what the glass nav bar blurs. The bar is next to NavDisplay in the Box and
    // not inside it, because Haze cannot blur a source that contains its own effect.
    val hazeState = rememberHazeState()

    Box(modifier = modifier.fillMaxSize()) {
        NavDisplay(
            backStack = backStack,
            modifier = Modifier.fillMaxSize().hazeSource(hazeState),
            onBack = goBack,
            // Only these two are public API in Nav3 1.1.6 — the scene-setup decorator is internal and
            // NavDisplay installs it itself, so listing it here does not compile.
            // rememberViewModelStoreNavEntryDecorator scopes each screen's ViewModel to its nav entry,
            // so it is cleared on pop rather than living as long as the Activity.
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = entryProvider<NavKey> {
                libraryEntries(
                    // Search is Library with its search field focused — `/library?focus=search`.
                    onSearchClick = { backStack.openOnHome(Library(focusSearch = true)) },
                    onChooseScreenshotClick = chooseScreenshot,
                    onResumeClick = { resumePoint -> backStack.add(resumePoint.destination()) },
                    onItemClick = { item -> backStack.add(item.destination()) },
                    onFilterClick = { filter -> backStack.openLibrary(filter) },
                    onBack = { backStack.removeLastOrNull() },
                    // The item no longer exists, so its screen cannot stay on the stack. Expo does
                    // `router.replace("/")` here, which lands Home with nothing behind it.
                    onItemDeleted = { backStack.popToHome() },
                    onChecklistStepClick = { step ->
                        when (step) {
                            ChecklistStep.TrySample -> backStack.add(SamplePicker(fromChecklist = true))
                            ChecklistStep.ShareScreenshot -> backStack.add(ShareGuide())
                            ChecklistStep.SaveOwnItem -> chooseScreenshot()
                        }
                    },
                )
                // Sign out and Delete account (on User settings) navigate nowhere. Both end the
                // session, and RemnaSessionGate then replaces this whole display with the Sign in
                // screen.
                profileEntries(
                    onBack = { backStack.removeLastOrNull() },
                    onOpenSettings = { backStack.addOnce(UserSettings) },
                    onOpenFeedback = { backStack.addOnce(Feedback) },
                    onOpenPaywall = { backStack.addOnce(Paywall) },
                    onNameSaved = { showToast(nameSaved, RemnaToastTone.Success) },
                    onFeedbackSent = {
                        backStack.removeTop(Feedback)
                        showToast(feedbackSent, RemnaToastTone.Success)
                    },
                )
                subscriptionEntries(
                    onClose = { backStack.removeLastOrNull() },
                    // Back to the screen that opened the paywall: the Profile tab, Preview or a
                    // draft. On Preview the user can now tap Analyze again.
                    onPurchased = {
                        backStack.removeTop(Paywall)
                        showToast(proPurchased, RemnaToastTone.Success)
                    },
                )
                intakeEntries(
                    onOpenDraft = { kind -> backStack.replaceTop(kind.draftDestination()) },
                    onOpenSavedItem = { event ->
                        backStack.replaceTop(savedItemDestination(event.kind, event.itemId))
                    },
                    onGoHome = { backStack.popToHome() },
                    onChooseAnotherScreenshot = chooseScreenshot,
                    onSampleFinished = finishSample,
                    // Preview stays under the sheet, with the screenshot still on the phone.
                    onScanLimitReached = { scanLimit = ScanLimitCause.Screenshot },
                )
                draftEntries(
                    onSaved = { itemId, calendarTitle ->
                        onboardingViewModel.mark(OnboardingMilestone.SavedOwnItem)
                        reviewPromptViewModel.onOwnItemSaved()
                        // The saved event's own screen, as Expo opens. The toast still shows over
                        // it: this host is above NavDisplay, not inside any one screen.
                        backStack.openOnHome(CalendarItemDetail(itemId))
                        showToast(eventSaved.format(calendarTitle), RemnaToastTone.Success)
                    },
                    onAlreadySaved = {
                        backStack.popToHome()
                        showToast(alreadySaved, RemnaToastTone.Success)
                    },
                    onExpiredWithEvent = { eventRemoved ->
                        backStack.popToHome()
                        val message = if (eventRemoved) expiredWithEvent else expiredEventLeft
                        showToast(message, RemnaToastTone.Info)
                    },
                    onLeft = { backStack.popToHome() },
                    onOpenChooseWord = { backStack.openChooseWord() },
                    // `add`, not `replaceTop`: Back from the review card belongs at word choice, so
                    // the user can pick a different word without losing the flow.
                    onOpenReview = { backStack.add(ReviewWord) },
                    // No toast, as in Expo: the item's own screen opening is the confirmation.
                    onItemSaved = { kind, itemId ->
                        onboardingViewModel.mark(OnboardingMilestone.SavedOwnItem)
                        reviewPromptViewModel.onOwnItemSaved()
                        backStack.openOnHome(savedItemDestination(kind, itemId))
                    },
                    // Every step of a switch replaces the screen showing. The old draft is not
                    // something to go back to while the server may hold another kind, and Back
                    // from the new draft belongs at Home, as after a first analysis.
                    onOpenSwitchKind = { backStack.replaceTop(SwitchKind) },
                    onKindSwitched = { kind -> backStack.replaceTop(kind.draftDestination()) },
                    onKindNotFound = { asked, backTo ->
                        backStack.replaceTop(backTo.draftDestination())
                        val message = when (asked) {
                            AnalysisKind.Calendar -> noEventFound
                            AnalysisKind.Vocabulary -> noWordFound
                            AnalysisKind.Place -> noPlaceFound
                            AnalysisKind.Contact -> noContactFound
                            AnalysisKind.Task -> noTaskFound
                            AnalysisKind.Reminder -> noReminderFound
                            AnalysisKind.Note -> noNoteFound
                        }
                        showToast(message, RemnaToastTone.Info)
                    },
                    // The server did not switch, so the draft the user had is the one to show.
                    onKindSwitchBlocked = { backTo ->
                        backStack.replaceTop(backTo.draftDestination())
                        scanLimit = ScanLimitCause.KindSwitch
                    },
                    onDraftExpired = {
                        backStack.popToHome()
                        showToast(draftExpired, RemnaToastTone.Info)
                    },
                    onBack = { backStack.removeLastOrNull() },
                    onSampleFinished = finishSample,
                )
                onboardingEntries(
                    // Intake takes a sample exactly as it takes a shared screenshot, including the
                    // question about a draft already in progress. Preview then replaces the picker.
                    onStartSample = intakeViewModel::onScreenshotChosen,
                    onSamplePickerSkipped = { backStack.removeLastOrNull() },
                    onShareGuideDone = {
                        onboardingViewModel.mark(OnboardingMilestone.ShareGuideSeen)
                        backStack.popToHome()
                    },
                    onBack = goBack,
                )
            },
        )

        TabNavBar(backStack = backStack, hazeState = hazeState, onScanClick = chooseScreenshot)

        IntakeDialogs(
            uiState = intakeState,
            onConfirmReplace = intakeViewModel::confirmReplace,
            onDismissReplace = intakeViewModel::dismissReplace,
            onDismissError = intakeViewModel::dismissError,
        )

        scanLimit?.let { cause ->
            ScanLimitSheet(
                cause = cause,
                onSeePro = {
                    scanLimit = null
                    backStack.addOnce(Paywall)
                },
                onDismiss = { scanLimit = null },
            )
        }

        RemnaToastHost(toasts)
    }
}

/**
 * The nav bar, above every screen. It shows only while the screen on top is a tab.
 *
 * It is one bar for the three tabs, so it stays in the composition when the tab changes. That is
 * what lets `RemnaFloatingNavBar` animate from the old tab to the new one. A bar inside each
 * screen would be a new bar on every tab change, with nothing to animate from.
 *
 * Not private, so `TabNavBarTest` can draw it over a back stack.
 */
@Composable
internal fun BoxScope.TabNavBar(backStack: NavBackStack<NavKey>, hazeState: HazeState, onScanClick: () -> Unit) {
    val tab = backStack.lastOrNull()?.navTab()
    // The bar fades out when a screen with no bar opens. It still needs a tab to draw during the
    // fade, so this keeps the last one.
    var lastTab by remember { mutableStateOf(RemnaNavTab.Home) }
    SideEffect { if (tab != null) lastTab = tab }

    AnimatedVisibility(
        visible = tab != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.BottomCenter),
    ) {
        RemnaFloatingNavBar(
            active = tab ?: lastTab,
            onTabClick = { backStack.openTab(it) },
            onScanClick = onScanClick,
            hazeState = hazeState,
        )
    }
}

/**
 * The tab a destination belongs to, or null for a screen with no nav bar.
 *
 * Not private, so `TabBackStackTest` can call it.
 */
internal fun NavKey.navTab(): RemnaNavTab? = when (this) {
    Home -> RemnaNavTab.Home
    is Library -> RemnaNavTab.Library
    Profile -> RemnaNavTab.Profile
    else -> null
}

/**
 * PLAN.md's restore rules, turned into destinations. [ResumePoint.None] cannot reach here — Home
 * hides the affordance — but a `when` that answers every case is cheaper than a crash if it ever
 * does.
 */
private fun ResumePoint.destination(): NavKey = when (this) {
    ResumePoint.Draft -> Draft
    ResumePoint.ChooseWord -> ChooseWord
    ResumePoint.ReviewWord -> ReviewWord
    ResumePoint.ReviewPlace -> ReviewPlace
    ResumePoint.ReviewContact -> ReviewContact
    ResumePoint.ReviewTask -> ReviewTask
    ResumePoint.ReviewReminder -> ReviewReminder
    ResumePoint.ReviewNote -> ReviewNote
    ResumePoint.SwitchKind -> SwitchKind
    ResumePoint.Preview, ResumePoint.None -> Preview
}

/**
 * The first screen of a draft of this kind: the form for an event, word choice for a word, and the
 * review screen for every other kind. A word has no card until a word is picked, so it stops at
 * word choice.
 */
private fun AnalysisKind.draftDestination(): NavKey = when (this) {
    AnalysisKind.Calendar -> Draft
    AnalysisKind.Vocabulary -> ChooseWord
    AnalysisKind.Place -> ReviewPlace
    AnalysisKind.Contact -> ReviewContact
    AnalysisKind.Task -> ReviewTask
    AnalysisKind.Reminder -> ReviewReminder
    AnalysisKind.Note -> ReviewNote
}

/**
 * `router.replace` in Expo Router terms: swap the screen showing instead of stacking on top of it.
 *
 * Preview uses it for everything it navigates to, because once a screenshot has been analyzed there
 * is nothing to go back to — Back from the draft belongs at Home, not at a preview of an upload
 * that has already happened.
 */
private fun NavBackStack<NavKey>.replaceTop(destination: NavKey) {
    if (isNotEmpty() && last() != Home) removeAt(lastIndex)
    add(destination)
}

/** Cancelling anywhere in the flow ends at Home, with nothing of the flow left behind it. */
private fun NavBackStack<NavKey>.popToHome() {
    while (size > 1) removeAt(lastIndex)
}

/**
 * Home, Library and Profile are tabs, not a stack: opening one twice must not put two of it behind
 * Back.
 *
 * Expo's nav bar says this with `router.replace`, which keeps exactly one tab alive. Here Home is
 * the root, so going to it is a pop and not a push. Library and Profile sit directly on Home, so
 * Back from them is Home.
 *
 * Not private, so `TabBackStackTest` can call it.
 */
internal fun NavBackStack<NavKey>.openTab(tab: RemnaNavTab) = when (tab) {
    RemnaNavTab.Home -> popToHome()
    RemnaNavTab.Library -> openOnHome(Library(focusSearch = false))
    RemnaNavTab.Profile -> openOnHome(Profile)
}

/**
 * A Library tile of Home: the list, with the chip of that tile chosen. It sits directly on Home
 * like the Library tab, and the "All" tile opens the same key as that tab.
 *
 * Not private, so `TabBackStackTest` can call it.
 */
internal fun NavBackStack<NavKey>.openLibrary(filter: LibraryFilter) = openOnHome(Library(filter = filter))

/** Opens [destination] on top. A second tap on the same row or button does not open it twice. */
private fun NavBackStack<NavKey>.addOnce(destination: NavKey) {
    if (lastOrNull() != destination) add(destination)
}

/**
 * Removes [destination] when it is the screen on top. An event of a screen can arrive after the
 * user already left it with Back, and then the screen under it must stay.
 */
private fun NavBackStack<NavKey>.removeTop(destination: NavKey) {
    if (lastOrNull() == destination) removeAt(lastIndex)
}

/**
 * Back to word choice.
 *
 * A pop when word choice is already underneath, which is the usual case: the user opened the review
 * card from it. A replace when it is not — a flow resumed from Home opens the review card with only
 * Home behind it, and popping there would leave the app.
 */
private fun NavBackStack<NavKey>.openChooseWord() {
    if (size > 1 && this[lastIndex - 1] == ChooseWord) removeAt(lastIndex) else replaceTop(ChooseWord)
}

/**
 * [destination] with Home behind it and nothing else, so Back from it means Home.
 *
 * Tabs: anything above Home comes off first, and a tab already showing is replaced rather than
 * repeated. That is also how the search entry re-focuses a Library that is already open.
 *
 * Saved items: Expo replaces only the top entry, which leaves `/choose-word` on the stack; going
 * back there hits a guard that bounces the user Home, so the Back arrow flashes a screen it never
 * meant to show. Clearing to Home first avoids that.
 */
private fun NavBackStack<NavKey>.openOnHome(destination: NavKey) {
    popToHome()
    add(destination)
}
