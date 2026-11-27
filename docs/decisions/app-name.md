# App name: Remnas

- Decided: 2026-10-07

## Decision

- On 2026-10-07 the user renamed the app from "Remna" to "Remnas".
- Reason: the user asked for the rename before market validation. The reason for the new name was not recorded.
- Text uses "Remnas". The wordmark is lowercase "remnas".
- The user plans to serve the landing page at `https://remnas.app` and to apply to the Claude for Startups program (said 2026-10-07).

### What was renamed

- App name, in-app strings, landing page copy and title, video text, the wordmark shape, docs.
- Backend messages shown to users.
- The product name inside the two AI prompts.
- A second decision on the same day: the Android `applicationId` is now `com.dong.remnas`. The debug build is `com.dong.remnas.debug`.
- Why `applicationId` changed now: it cannot change after a Play release.

### What was not renamed, on purpose

- The Kotlin package and `namespace` `com.dong.remna`.
- Class names (`RemnaTheme` and so on) and `Theme.Remna`.
- The repo and folder name.
- The API host `remna-api.studygo.id.vn`. (Later replaced by `staging.remnas.app`, see `backend-hosting.md`.)
- Headers `X-Remna-Device-Id` and `x-remna-screenshot-token`, and JWT `iss` / `aud`.
- The drawable file name `ic_wordmark_remna.xml`, code comments and test names.

## Notes

- Write "Remnas" in user-visible text and docs. Do not "fix" the old name in the code package, identifiers or API names.
- Google sign-in needs an Android OAuth client for `com.dong.remnas.debug` in Google Cloud. Only the user can create it. If Google sign-in fails on a device, check this first.
- The old debug app `com.dong.remna.debug` may still be installed on the emulator next to the new one.
- Play Console: on 2026-10-14 the first upload failed because the Play Console app had the package `com.dong.remna`. The user created a new Play app `com.dong.remnas`. The old app stays unused (see `status-history.md`).
- Wordmark: use `tools/wordmark/make_wordmark.py` (README in that folder). It writes the Android drawable, `WORDMARK_WIDTH` in `SplashScreen.kt`, and `landing/src/brand-shapes.ts`. It needs fontTools and the Bricolage Grotesque variable TTF. Both are ignored by git.
