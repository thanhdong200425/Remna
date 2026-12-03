# Remnas Android

Native Kotlin / Jetpack Compose app for Remnas. Product behavior and parity history live in
`PLAN.md` and the `expo-parity` git tag; the API contract lives in `../nestjs-backend/CLAUDE.md`.
Do not invent product behavior, API contracts, schemas, retention policies, or UX — surface
conflicts and ask.

## Architecture

Single Gradle module (`:app`), packages by feature, three layers:

```
   ui  ──────────>  domain  <──────────  data
```

`domain` depends on nothing. `data` and `ui` both depend on `domain`, never on each other. A
ViewModel never sees a DTO; a repository implementation never sees a UI state class.

Stack, pinned to the versions Monee already proves: Hilt + KSP, **Navigation 3**, Retrofit 3 +
kotlinx.serialization, OkHttp 5, DataStore Preferences, Coil 3, Haze 1 (the blur of the glass nav bar),
Spotless/ktlint, JUnit 4 + Turbine.

- **No Room, no local database.** Repositories are the cache: a `@Singleton` holding a
  `MutableStateFlow`, serving reads from it and refreshing from the network on demand. Screens must
  tolerate an empty first frame.
- **DataStore holds the in-flight analysis flow, the selected Android calendar id, the Anki
  preferences (deck, switch value, note type id), a device id, the encrypted auth session, the
  onboarding progress, the typed "Other" answer of the acquisition question (until it is sent), and
  the flag that the In-App Review was requested.** The refresh token is encrypted with an Android
  Keystore key before it is written; the access token stays in memory. The onboarding progress is
  saved once per install, and sign out does not reset it. The review flag is also kept. Sign out keeps the Anki preferences too. This replaces
  `expo/src/lib/flow-storage.ts` (`localStorage` over SQLite).
- **Errors are values.** Repositories return `AppResult<T>` and never throw across a layer boundary.
  Map HTTP failures to `DomainError` **once**, in the network layer.
- **UI state**: one flat state class per screen plus a channel for one-shot events. Flat rather than
  `Loading | Success | Error`, because refresh-with-data-showing must be representable.

## Scope

In: Calendar, Vocabulary, Place, Contact, Task, Reminder and Note flows on Android, authentication UX
(email, email code, Google), and onboarding (the intro before Sign in, the acquisition question, a
sample demo, the share guide, the Home checklist). The Google Play In-App Review is in scope since
2026-12-03.
Firebase Analytics is in scope since 2026-10-31. See `docs/firebase-analytics.md` for the approved
tracking plan, build configuration and DebugView setup.
Firebase Crashlytics is in scope since 2026-11-17. See `docs/firebase-crashlytics.md` for what is
collected, the debug switch and how to test a crash.

Out, unless the user expands it: CI for this app, iOS, dark mode, offline support.

Vietnamese is in scope since 2026-11-19 (see "Vietnamese" in `PLAN.md`). Every new user-visible
string goes in `res/values/` **and** `res/values-vi/`; lint `MissingTranslation` fails the build if
one is missing. Brand and app names are `translatable="false"`. Compose UI tests force the `en`
locale in `setRemnaContent`, so their English text assertions pass on any device.

The app needs a session. A signed-out user sees Sign in and nothing else, except on a new install:
there the three intro pages, then the question "Where did you hear about Remnas?", then a sample
demo (an example result, no AI call) show first, one time. Every product API call sends the access
token (`BearerInterceptor` and `TokenAuthenticator` in `core/data/network`). Do not add the token to
a call by hand.
