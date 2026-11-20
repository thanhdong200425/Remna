# Firebase Crashlytics

Approved 2026-11-17: automatic crash and ANR reports only.

- Collection is on by default in release and off by default in debug.
- The app does not call the Crashlytics API: no user ID, no custom keys, no custom log lines and
  no recorded caught (non-fatal) exceptions.
- There is no UI for it and no test-crash button in the app.
- It uses the same Firebase project and `google-services.json` files as Analytics. See
  `firebase-analytics.md`, "Firebase configuration".

## What is collected

- Crashes: Kotlin/Java exceptions that nothing catches.
- ANRs (the app does not respond): Crashlytics reports them on Android 11 and later.
- Each report has the stack traces of the threads, the exception type and message, device model,
  Android version, app version, and a Firebase installation ID.
- Firebase Sessions comes with Crashlytics. It sends session start events for the crash-free
  statistics. It sends nothing while Crashlytics collection is off (firebase-sessions 3.0.0 logs
  "Sessions SDK disabled through data collection").
- Analytics breadcrumbs: when Analytics is also on, a crash report can show the last Analytics
  events. These are the events and parameters of the Analytics tracking plan.
- Crashlytics also logs the automatic Analytics event `app_exception` when a crash happens. It
  follows the Analytics collection setting, so it is off in debug unless `debug.analyticsEnabled`
  is on.
- Not collected: native (NDK) crashes. `firebase-crashlytics-ndk` is not added.

## Build configuration

| Part | Artifact or ID | Version |
| --- | --- | --- |
| Library | `firebase-crashlytics` | 20.0.0, from Firebase BoM 34.0.0 |
| Gradle plugin | `com.google.firebase.crashlytics` | 3.0.8 |

- Keep BoM 34.0.0. BoM 35.1.0 was rejected for Analytics because of Kotlin 2.4 metadata.
- `firebase-crashlytics` 20.0.0 and `firebase-sessions` 3.0.0 need kotlin-stdlib 2.0.21. The
  Kotlin 2.2.10 compiler of this repository reads it.
- Plugin 3.0.8 is the newest version (2026-08). It builds with AGP 9.3.1, Gradle 9.5.0 and the
  configuration cache.

The switch is a manifest placeholder in `app/build.gradle.kts`:

| Build | `firebase_crashlytics_collection_enabled` | Change it |
| --- | --- | --- |
| Debug | `false` | `debug.crashlyticsEnabled=true` in gitignored `android/local.properties` |
| Release | `true` | Not possible |

- `AndroidManifest.xml` sets the meta-data from `${crashlyticsCollectionEnabled}`.
- Debug without `google-services.json`: the build works. Firebase does not start, so nothing is
  sent.
- Debug with `debug.crashlyticsEnabled=true` but without `app/src/debug/google-services.json`: the
  build fails with a clear message. This is the same check as `debug.analyticsEnabled`.
- Release without `app/src/release/google-services.json`: the build fails. No placeholder config is
  generated.
- The app never calls `setCrashlyticsCollectionEnabled()`. So only the manifest value counts.
- The debug and the Analytics switches are separate. One can be on while the other is off.

## Test a crash on a debug build

You need `app/src/debug/google-services.json` for `com.dong.remnas.debug`.

1. Add to `android/local.properties`:

   ```properties
   debug.crashlyticsEnabled=true
   ```

2. Build and install. Optional: turn on Crashlytics debug logs.

   ```sh
   cd android
   ./gradlew :app:installDebug
   adb shell setprop log.tag.FirebaseCrashlytics DEBUG
   adb logcat -s FirebaseCrashlytics
   ```

3. Open the app. Then crash it from the shell:

   ```sh
   adb shell am crash com.dong.remnas.debug
   ```

4. Open the app again. Crashlytics sends the saved report at the next start.
5. Open Firebase Console → Crashlytics and pick the app `com.dong.remnas.debug`. The first report
   can take a few minutes.

After the test:

1. Remove `debug.crashlyticsEnabled=true` (or set it to `false`).
2. Rebuild and install again: `./gradlew :app:installDebug`.
3. Reset the log level: `adb shell setprop log.tag.FirebaseCrashlytics INFO`.

- With the switch off, Crashlytics still keeps crash data on the device.
- Firebase says this data is sent when collection is turned on later. So the first build with the
  switch on can also send older debug crashes. Clear the app data first if you do not want that.

## R8 mapping upload

- Release has R8 since versionCode 10 (`isMinifyEnabled = true`). Versions up to 9 had no R8 and
  no mapping file.
- `bundleRelease` runs `uploadCrashlyticsMappingFileRelease`: it uploads the mapping file to
  Firebase, so Crashlytics shows the real class and method names. That needs the network and the
  release `google-services.json`.
- A local test build that will never be uploaded skips it:
  `./gradlew --no-daemon assembleRelease -x uploadCrashlyticsMappingFileRelease`.
- `app/proguard-rules.pro` keeps file names, line numbers and exception class names for the reports.
- Every build also gets the plugin resource `com.google.firebase.crashlytics.mapping_file_id`.
  Without R8 it is all zeros.
- The plugin also tries to add Git commit information for App Quality Insights. Today it writes
  `NO_SUPPORTED_VCS_FOUND`, because the Git folder is the parent of `android/`. So no commit
  information goes into the app.

## Data boundaries

- Stack traces and exception messages are sent as they are.
- So never put user content in an exception message. User content means screenshots, file names,
  URIs, OCR or item text, search text, names, email, auth codes, tokens, purchase tokens and
  backend error messages. Use fixed text or a code.
- Repositories return `AppResult` and do not throw across layers. Only a crash that nothing catches
  reaches Crashlytics.
- Do not add `setUserId`, custom keys, `log()` or `recordException()` without a new approval.
- Firebase still adds its own installation ID and device metadata.
- This code changes no Firebase Console setting and no retention policy.

References: [Get started](https://firebase.google.com/docs/crashlytics/android/get-started),
[Customize crash reports](https://firebase.google.com/docs/crashlytics/android/customize-crash-reports),
[Deobfuscated reports](https://firebase.google.com/docs/crashlytics/android/get-deobfuscated-reports),
[SDK releases](https://firebase.google.com/support/release-notes/android).

## Verification — 2026-11-17

- `./gradlew assembleDebug testDebugUnitTest spotlessCheck` passed.
- The merged debug manifest has `firebase_crashlytics_collection_enabled=false`. The merged release
  manifest has `true`.
- In a copy without `google-services.json`, the debug build worked and skipped
  `processDebugGoogleServices`. With `debug.crashlyticsEnabled=true` it failed with the expected
  message. The release config task failed with "File google-services.json is missing".
- Crashlytics adds no Android permission to the merged manifests.
- Device check on the `Pixel_10_Pro_XL` emulator (Android 17), debug build with
  `debug.crashlyticsEnabled=true`:
  - logcat: "Initializing Firebase Crashlytics 20.0.0 for com.dong.remnas.debug" and "automatic
    data collection ENABLED by firebase_crashlytics_collection_enabled manifest flag";
  - `adb shell am crash` gave "shell-induced crash", then "Crashlytics report successfully enqueued
    to DataTransport";
  - the upload to `crashlyticsreports-pa.googleapis.com` answered HTTP 200 (crash at 10:31:51 +07).
- After the check, `local.properties` was restored and the debug app was installed again. logcat
  then showed "automatic data collection DISABLED" and "Sessions SDK disabled through data
  collection".
- Not checked yet: the report in Firebase Console.
