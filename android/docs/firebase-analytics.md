# Firebase Analytics

Approved 2026-10-31: Android Analytics, manually logged recommended events plus custom events,
collection on by default in release, off by default in debug, no advertising collection and no
application user ID. No consent UI was requested. Crash reporting (Firebase Crashlytics) is in
scope since 2026-11-17; see `firebase-crashlytics.md`.

## Firebase configuration

1. In your existing Firebase project, enable Google Analytics under Project settings → Integrations.
2. Register the release Android app **com.dong.remnas**. Download its `google-services.json` to
   `android/app/src/release/google-services.json` (create the directory if needed).
3. For DebugView, register **com.dong.remnas.debug** in the same Firebase project and download its
   configuration to `android/app/src/debug/google-services.json`.
4. These files are gitignored. They contain client configuration, not service account credentials.
   Never place a Firebase Admin/service account JSON in the app.

The Google services plugin generates Firebase resources and Firebase's provider initializes the
SDK. Debug builds work without configuration and send nothing. Explicitly enabling debug Analytics
without its configuration fails the build. Release builds require configuration and fail rather
than silently shipping without Analytics. A root `android/app/google-services.json` is also supported
by the plugin, but must contain the matching package for every build using it.

The dependency is the main `firebase-analytics` module (no deprecated `-ktx` module), using Firebase
BoM 34.0.0 for compatibility with this repository's Kotlin 2.2.10. BoM 35.1.0 was compile-tested and
rejected because its measurement dependencies carry Kotlin 2.4 metadata.

## DebugView verification

Add to gitignored `android/local.properties`:

```properties
debug.analyticsEnabled=true
```

Build/install, then enable DebugView on the device:

```sh
cd android
./gradlew :app:installDebug
adb shell setprop debug.firebase.analytics.app com.dong.remnas.debug
```

Open Firebase → Analytics → DebugView. Navigate through sign in, select a synthetic screenshot,
analyze it, save an item, and exercise onboarding and the paywall. Debug billing is the existing
fake billing implementation; its events verify instrumentation, not a real Play purchase.

Check that screen names contain no route arguments, failure events carry only a fixed code,
repeated milestone writes emit once, cancelled/pending purchases never emit completed, and a second
tap while buying emits no additional started event.

After verification:

```sh
adb shell setprop debug.firebase.analytics.app .none.
```

Remove `debug.analyticsEnabled=true` (or set false), rebuild and reinstall to disable debug collection.
DebugView's adb flag alone does not override the app's collection setting. Release collection is
on for real devices; no user-facing collection toggle is exposed by this implementation.

### Firebase Test Lab (added 2026-11-25)

- The manifest sets `firebase_analytics_collection_enabled` to `false`. The SDK logs nothing,
  not even `first_open`, until the app decides.
- `RemnaApplication.onCreate()` turns collection on when `BuildConfig.ANALYTICS_ENABLED` is true
  and the device is not on Firebase Test Lab (`Settings.System` value `firebase.test.lab` is
  `"true"`). See `core/data/analytics/TestLab.kt`.
- Why: the Play pre-launch report runs every upload on Test Lab. Its robots counted as new users
  that stopped at Sign in, so the onboarding funnel looked worse than it is.
- Data before the first build with this change still contains robot installs.

## Tracking plan

| Event | When | Parameters |
| --- | --- | --- |
| `login` | Explicit password, email code or existing Google account sign-in succeeds and session is persisted | `method`: password/email_code/google |
| `sign_up` | Email verification creates an account, or Google returns isNewUser, after session persistence | `method`: password/google |
| `screen_view` | Top Compose destination changes, including returning via Back | `screen_name`: static allowlisted name; `screen_class`: RemnaCompose |
| `screenshot_selected` | Intake receives a chosen screenshot, before replacement confirmation or staging | `source`: share/picker/sample |
| `analysis_started` | A staged screenshot starts the initial analyze operation | none |
| `analysis_completed` | Initial analyze and local flow persistence succeed | `kind`: calendar/vocabulary/place/contact/task/reminder/note; `outcome`: draft/existing_item |
| `analysis_failed` | Initial analyze fails, including nothing found or scan limit | `error_code`: allowlisted API code, offline/unreachable/screenshot_copy_failed/api_error/unknown |
| `item_saved` | Finalize succeeds and the local flow is cleared (including resumed calendar finalization) | `kind` |
| `onboarding_milestone` | A milestone is persisted for the first time on this installation | `milestone`: intro_seen/sample_picker_done/sample_tried/share_guide_seen/shared_from_another_app/saved_own_item/checklist_hidden/acquisition_asked |
| `acquisition_answer` | User picks an answer on the acquisition question, or taps Skip (since vc11, 2026-12-03) | `channel`: play_store/tiktok/youtube/instagram/product_hunt/hacker_news/google/ai_chat/friend/other/skipped |
| `in_app_review_requested` | The request for the Google Play rating popup succeeded (since vc11, 2026-12-03) | none |
| `pro_plan_selected` | User changes the selected plan | `plan`: monthly/yearly |
| `pro_purchase_started` | A purchase attempt is accepted | `plan` |
| `pro_purchase_completed` | Billing succeeds after backend verification | `plan` |
| `pro_purchase_failed` | Billing returns a failure other than cancellation or pending | `plan` |
| `pro_purchase_cancelled` | User cancels the purchase sheet | `plan` |
| `pro_purchase_pending` | Billing reports pending payment | `plan` |
| `pro_restore_started` | Restore attempt is accepted | none |
| `pro_restore_completed` | Restore succeeds | `is_pro`: string true/false |
| `pro_restore_failed` | Restore fails (including pending) | none |

A default yearly selection is not a user selection event. Opening the paywall uses `screen_view`.
Session restoration, token refresh and password reset do not log login/sign_up. An existing saved
item returned by analyze or calendar reservation does not log item_saved. Samples use the same
analysis/save events; source=sample is emitted at intake. Kind switching is not initial analysis.
IntroSeen and SamplePickerDone are existing product flags and can also mean bypassed/skipped;
these events reflect the flags, not proof that every intro/demo page was viewed.

Since 2026-11-25 a new install sees a sample demo between the intro and Sign in (screen
`sample_demo`). The demo marks `sample_tried` when its example result shows, and
`sample_picker_done` when the user leaves it (Try it with your screenshot, or Skip). The demo
result is written by hand, so it logs no `screenshot_selected`, `analysis_completed` or `item_saved`.

Screen events wait until the host lifecycle is RESUMED, so permission dialogs cannot cause
Firebase to discard the first screen_view as a background event. They deduplicate the current screen type across recomposition/rotation; navigating between
two items of the same kind does not emit an additional view. A return after another screen does.
Analytics is best effort: no durable outbox or exactly-once delivery is promised across process death.
A purchase that completes later outside an active buy attempt has no custom completed event here.
Firebase can independently collect its standard lifecycle and in-app purchase events.

### Acquisition question and In-App Review (vc11, 2026-12-03)

- New screen name `acquisition` (`AnalyticsScreen.Acquisition`). The question shows once per install,
  between the intro and the sample demo.
- `acquisition_answer` has one parameter, `channel`. The value `skipped` means the user tapped Skip.
- The milestone `acquisition_asked` is logged once, when the question is done (`onboarding_milestone`).
- The typed text of "Other" never goes to Analytics. The app stores it on the device and sends it
  once after sign-in with `POST /feedback` (prefix `[acquisition] `).
- `in_app_review_requested` means only that the request to Google succeeded. Google decides if the
  popup shows, and the app cannot know. So this event is not a count of ratings.
- The parameter is `channel`, not `source`, because GA4 already has a built-in `source` dimension.
- The app sets no user property for the answer. The answer is only an event parameter.

## Data boundaries and extending tracking

`AnalyticsTracker` is a domain interface; only its data implementation imports Firebase. Inject it
where a confirmed action occurs and call `analytics.track(AnalyticsEvent.<factory>(...))`.
The safe wrapper prevents SDK failures from breaking product operations. Tests use a recording
tracker. Extend the private-constructor event factories with approved enums/metadata and tests;
there is deliberately no public arbitrary event/parameter API.

Never pass screenshots, file names, URIs, OCR, item text, search text, names, email, auth codes,
tokens, purchase tokens, backend error messages or exception messages. Navigation keys can contain
these, so screen mapping is explicit and never uses `toString()`. Unknown server error codes map to
`api_error`. The app does not call setUserId. It sets one user property, `app_language`: `en` or
`vi`, the language of the app (since 2026-11-19). The app sets it at start and when the user picks a
language on the first intro page or in Profile. It is not private data. Firebase still uses its own
app-instance identifiers and automatic usage/device metadata.

The manifest removes AD_ID, disables Advertising ID collection and ad personalization signals,
and sets ad storage and ad user data defaults to denied. Automatic Activity screen reporting is
disabled because this is a single-Activity Compose app. Analytics session/engagement collection
remains enabled in release.

For aggregated reporting of custom parameters, configure the desired event-scoped custom dimensions
in your linked GA4 property (for example source, kind, outcome, error_code, milestone, plan, is_pro).
To split reports by language, also add `app_language` as a user-scoped custom dimension.
Since vc11, the property also has the event-scoped custom dimension `channel`. It was created on
2026-12-03 in GA4 → Admin → Custom definitions:

- Dimension name: `Channel`. Scope: Event. Event parameter: `channel`.
- Data shows in reports after about 24 hours, and only for events sent after the dimension exists.

No retention, audience, advertising integration, or console configuration is changed by this code.

References: [Android setup](https://firebase.google.com/docs/android/setup),
[logging events](https://firebase.google.com/docs/analytics/android/events),
[DebugView](https://firebase.google.com/docs/analytics/debugview),
[data collection](https://firebase.google.com/docs/analytics/configure-data-collection),
[SDK releases](https://firebase.google.com/support/release-notes/android).

## Device verification — 2026-10-31

Both supplied configuration files were validated: project `remnas`, project number `442579432007`,
release package `com.dong.remnas` and debug package `com.dong.remnas.debug`. Each file contains both
clients; this is valid. Generated resources select different Firebase App IDs for the two packages.
Neither configuration file is tracked by Git.

Verified on the running Pixel 10 Pro XL emulator:

- Firebase initialization successful with the debug App ID.
- Remote Analytics configuration fetched with HTTP 200; event uploads acknowledged with HTTP 204.
- SDK logs show debug mode enabled and advertising storage, advertising user data and personalization
  denied. The merged debug/release manifests contain no AD_ID permission.
- `onboarding_milestone` with `intro_seen` and manual `screen_view` with `auth_welcome` reached the
  measurement service and were uploaded.
- An initial permission dialog exposed a lifecycle bug: Firebase discarded screen_view while the
  Activity was paused. Tracking now waits for RESUMED; its regression test passes, and the emulator
  emitted auth_welcome after closing the dialog with the updated APK.
- Debug APK and release APK builds, Spotless and 1,022 JVM unit tests passed.

The user also confirmed Firebase Console DebugView with a screenshot showing first_open,
session_start, screen_view and onboarding_milestone, with debug_event=1. This verifies receipt in
Firebase as well as the upload path. GA4 custom dimensions have not been configured or verified.

Local test environment: PostgreSQL and Redis were started with the existing Compose configuration;
all 13 Prisma migrations are applied. NestJS was started locally on port 3001 with
`DEV_PLAN_SWITCH=true` for fake debug billing. No hosted infrastructure was deployed.
The debug app has Android 17 ACCESS_LOCAL_NETWORK granted so it can reach that API.

After Console verification, debug.analyticsEnabled was reset to false, the emulator DebugView flag
was disabled, and a debug APK with collection off was rebuilt and installed. Release collection
remains enabled. Authenticated sample/save/Pro journeys and real Play payments were not exercised
in this device check. Logs used for the checks remain outside the repository.
