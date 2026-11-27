# Firebase Crashlytics

- Decided: 2026-11-17
- Technical details: `android/docs/firebase-crashlytics.md`.

## Decision

- On 2026-11-17 the user asked to add Crashlytics ("oke thêm crashlytics đi"). This expanded the scope: crash reporting was out of scope before.
- The Analytics choices were copied:
  - On in release, off in debug. A `debug.crashlyticsEnabled=true` switch in `android/local.properties` turns it on in debug.
  - No user ID, no custom keys, no logs, no non-fatal recording.
- Firebase BoM stays 34.0.0 (Kotlin 2.2.10). Crashlytics plugin 3.0.8.
- Release had no R8 at that time, so there was no mapping upload yet.
- The privacy page now discloses crash reports.

## Build and release

- PR #19 (branch `feature/crashlytics`).
- Emulator check (Pixel_10_Pro_XL, emulator-5554): the report uploaded with HTTP 200 at 10:31:51 +07. The Firebase Console was not checked.
- 2026-11-17: the release bundle 8.0 (versionCode 8) was built from branch `feature/crashlytics` (before PR #19 was merged).
  - versionCode is set in the gitignored `android/local.properties` (it was 7 / 7.0).
  - File: `~/Desktop/remnas-8.0-vc8.aab`. Signed with the upload key (jar verified). API base `https://staging.remnas.app/api/`. Crashlytics on.
- Later on 2026-11-17: PR #19 was merged (main = the 8.0 build source). The live privacy page shows Crashlytics. The user declared "Crash logs" and "Diagnostics" in Play Data safety and uploaded 8.0 (vc8) to production. It waited for Google review.
  - A staged rollout was suggested.
- vc9 was built on 2026-11-20 (see `vietnamese-version.md`).

## Open

- After approval: check Firebase Console, Crashlytics, for `com.dong.remnas`.

## Notes

- Why: crash data is new personal data, so the privacy page and Data safety must match the build.
- Do not add `setUserId`, custom keys, `log()` or `recordException()` without a new approval.
- Keep the privacy page in sync.
