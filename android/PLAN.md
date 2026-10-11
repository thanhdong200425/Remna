# Remnas Android migration plan

Rewrite of the Expo app as a native Kotlin / Jetpack Compose app against the same backend.
Conventions, decisions and working agreement live in `CLAUDE.md`; this file is the build order.

**Parity reached at M4 (2026-09-16), and both post-parity jobs are done.** The landing page moved to
`../landing/`; `../expo/` was deleted. Every `expo/src/...` path below still names a real file — read
it with `git show expo-parity:<path>`.

**Not in scope:** analytics, crash reporting, backend deployment, iOS, Play release
infrastructure, dark mode, offline support. Authentication UX is in scope as of the Auth section
below. CI covers only the landing page's Pages deploy; nothing builds or tests this app in CI.

## Milestones

Each milestone closes only when `./gradlew assembleDebug testDebugUnitTest spotlessCheck` passes
**and** the flow has been driven on a device against the running backend, with what was not covered
reported.

| # | Milestone | Exit criteria |
|---|---|---|
| **M0** | Foundation | App launches to an empty Home. Gradle + Hilt + Nav3 + Retrofit + DataStore + theme + design system in place; LAN-IP base URL resolving. |
| ~~**M1**~~ | ~~Intake and analyze~~ | **Done 2026-09-09.** Share Sheet and photo picker both reach Preview; Analyze uploads and routes to draft / existing item / nothing-found. Device-verified on a Pixel 10 Pro against the running NestJS backend. |
| ~~**M2**~~ | ~~Calendar draft → event~~ | **Done 2026-09-14.** Draft card with validation and pickers; calendar permission; reserve → create → finalize, crash-safe. Device-verified on a Pixel 10 Pro against the running NestJS backend, including a killed-mid-confirm resume that finalized without creating a second event. |
| ~~**M3**~~ | ~~Library~~ | **Done 2026-09-16.** Home, library list with search/filter/grouping, both detail screens, screenshot rendering, delete. Device-verified on a Samsung A55 against the running NestJS backend, including a create-then-delete round trip that removed the Android event, and a delete with calendar access off that kept the item and said why. |
| ~~**M4**~~ | ~~Vocabulary~~ | **Done 2026-09-16.** Word choice with inline highlighting, typed-word fallback, card review, finalize. Plus the Compose UI suite over all nine screens, at 320 dp and font scale 1.3. Device-verified on the emulator against the running NestJS backend. |

M0–M3 is the shipped Calendar flow. M4 was the flow still in progress in Expo, so its differences
were each approved with the user rather than inferred; they are in the divergence list below.

## Package layout

```
com.dong.remna
├── core
│   ├── common          # dispatchers, formatters, ported pure logic
│   ├── data
│   │   ├── analysis    # AnalysisFlowRepository, RemnaApi, DTOs, mappers
│   │   └── network     # ApiCall, DomainError mapping, OkHttp/Retrofit modules
│   ├── datastore       # AnalysisFlowDataStore, SelectedCalendarDataStore
│   ├── designsystem    # theme/ + components/ (the ported ui/ primitives)
│   ├── domain          # models, repository interfaces
│   └── ui              # shared composables, screenshot loading
│       └── anki        # the Anki switch, "Send to Anki", the deck sheet, and their one ViewModel
├── feature
│   ├── intake          # Preview screen, photo picker, share-intent handling
│   ├── draft           # Calendar draft, vocabulary card, word choice
│   └── library         # Home, Library, both detail screens
└── navigation          # Nav3 back stack, destinations
```

`AnalysisFlowRepository` lives in `core/data/analysis`, not in a feature: intake, draft **and** Home
(its resume affordance) all read it. Same reasoning Monee applies to its write coordinators.

## Screen inventory

| Expo route | Compose destination | Feature | Notes |
|---|---|---|---|
| `app/index.tsx` | `Home` | library | Resume affordance, picker entry, recent items |
| `app/library.tsx` | `Library` | library | Search, all/calendar/vocabulary filter, day grouping |
| `app/preview.tsx` | `Preview` | intake | Confirm before anything is uploaded |
| `app/draft.tsx` | `Draft` | draft | Calendar card or vocabulary card by `analysis.kind` |
| `app/choose-word.tsx` | `ChooseWord` | draft | Vocabulary only |
| — | `SwitchKind` | draft | **No Expo route.** The wait while a draft moves to another kind. Added in step 1b. |
| `app/calendar-item/[id].tsx` | `CalendarItemDetail(id)` | library | |
| `app/vocabulary-item/[id].tsx` | `VocabularyItemDetail(id)` | library | |
| `app/handle-share.tsx` | — | — | **No destination.** Intent handling in `MainActivity` resolves straight to `Preview`; `+native-intent.ts` and the redirect screen disappear. |
| `app/index.web.tsx` | — | — | Landing page. Left with the Expo app and lives in `../landing/`. |

`_layout.tsx`'s `AnalysisFlowProvider` becomes an injected `@Singleton` repository, not a composition
local.

## Domain model

Direct ports of `expo/src/types/`, validated against the backend zod schemas in
`nestjs-backend/src/*/**.schemas.ts`. Nullable stays nullable.

- `PendingScreenshot(uri, name, mimeType, idempotencyKey)` — `mimeType` is a sealed/enum of
  `image/png`, `image/jpeg`, `image/webp` only.
- `CalendarDraft` — wall-clock `startDate`/`startTime`/`endDate`/`endTime` as `LocalDate`/`LocalTime`
  (see below), `timeZone`, `location`, `notes`, `reminderMinutesBeforeStart`, plus
  `needsReviewFields: List<CalendarField>` and `warnings: List<CalendarWarning>`.
  `ReservationDraft` is the same minus those last two.
- `VocabularyDraft(sourceSentence, candidates, selectedTerm)`; `VocabularyCandidate` is a complete
  card plus `surfaceForm` and `origin`. Server caps detected candidates at 4, stored at 8.
- `AnalyzeResponse` is a sealed interface: `Draft(kind, reused, analysisId, expiresAt, draft)` or
  `ExistingItem(kind, item)` — discriminated on the wire by `outcome`.
- `PersistedFlow(pendingScreenshot, analysis, vocabularySelection, pendingFinalization)`.

**Dates:** the draft keeps wall-clock strings plus an IANA zone, because that is the wire shape
`calendar.schemas.ts` requires. **Every comparison and every span resolves through that zone first**
(`core/common/CalendarDateTime.kt`), for two reasons the Expo code gets wrong:

- The server compares the resolved instants with Luxon, in the draft's timezone. Expo compares the
  raw `"YYYY-MM-DDTHH:mm"` strings lexicographically, so around a daylight-saving transition the
  client can pass a draft the server then answers 422 for.
- The event that results is an instant range — its `DTSTART`/`DTEND` come from the server's
  `startAt`/`endAt` — so a wall-clock subtraction would label a genuinely 47-hour event "2 d".

Written on **kotlinx-datetime** (see `CLAUDE.md` → Dependencies), except the locale-aware labels,
which stay on `java.time` in `core/common/CalendarLabels.kt`. Serialize back to the same
`YYYY-MM-DD` / `HH:mm` strings the API requires — those regexes are the contract, and they gate
parsing before the library sees the value.

## API mapping

Base URL ends `/api`. One `RemnaApi` Retrofit interface, one file.

| Call | Retrofit |
|---|---|
| Analyze | `@Multipart POST("analyses")` — `@Part screenshot`, `@Part("context")` JSON string, `@Header("Idempotency-Key")` |
| Reserve | `POST("analyses/{id}/reservation")` → `ReservationResponse(analysisId, kind, status, draft, startAt, endAt)` |
| Finalize (calendar) | `POST("analyses/{id}/finalize")` with `{androidCalendarId, androidEventId}` |
| Finalize (vocabulary) | same path, body is the reviewed card |
| Typed term | `POST("analyses/{id}/selection")` with `{term}` → draft with `selectedTerm` set |
| Switch kind | `POST("analyses/{id}/kind")` with `{kind, context}` → the analyze draft envelope, on the new kind. Through the analyze client: the model can run. |
| Cancel | `DELETE("analyses/{id}")` — treat 404 as success |
| Items | `GET`/`DELETE` on `items[/{id}]` — every kind in one list; the envelope's `kind` picks the DTO |
| Link an Anki note | `PUT("items/{id}/anki-note")` with `{noteId}` → 204, no body. Vocabulary only. No item comes back on purpose: an item answer rotates the screenshot token the open word screen still uses. |

`context` is `{now, timeZone, locale}` — ISO-8601 with offset, IANA zone, BCP-47 locale.

**Two client-level details that will bite if missed.** OkHttp's default read timeout is 10 s and
analyze can block ~125 s, so analyze needs its own derived client with a raised read timeout — do
not raise it globally. And the analyze call goes behind a repository, because it may later change
to submit+poll or a split upload (`../nestjs-backend/CLAUDE.md`).

Errors: `{code, message, fieldErrors?}` → `DomainError`, mapped once in `core/data/network`.
`UNSUPPORTED_SCREENSHOT` is a normal outcome the UI explains, not a crash. `fieldErrors` maps onto
the draft form fields.

## The analysis flow state machine

Ported from `expo/src/components/analysis-flow-provider.tsx`. This is the highest-risk part of the
migration and the sequence is not negotiable.

**New screenshot** (`setPendingScreenshot`) — **now asks first** when a flow is in progress, stating
that a pending calendar event will be deleted. On confirm: delete the orphaned Android event → cancel
the draft server-side → delete the cached file → reset to a flow holding only the new screenshot.

**Analyze** — `outcome: draft` stores the analysis and routes to `Draft` (calendar) or `ChooseWord`
(vocabulary). `outcome: existing_item` clears the flow, deletes the cached file, and routes to that
item's detail screen — identical bytes reuse the saved item.

**Confirm calendar** — the crash-safety invariant:

1. If `pendingFinalization` already exists, **skip to step 5.** A resumed flow must never create a
   second event.
2. `POST reservation` → server returns resolved `startAt`/`endAt`.
3. Create the Android event via `CalendarContract`.
4. **Persist `pendingFinalization` and await the write before continuing.** The Expo code calls
   `writeFlow` synchronously here rather than waiting for its effect, for exactly this reason: a
   crash between step 3 and step 5 with nothing persisted orphans a real event in the user's
   calendar forever.
5. `POST finalize` → clear the flow, delete the cached file.

**Confirm vocabulary** — finalize with the reviewed card, clear, delete cached file. No device state,
so no `pendingFinalization`.

**Switch kind** — added in step 1b. The draft screens show kind chips (`KindSwitcher`): the kinds in
`alternativeKinds` are chips, every other kind is behind "More". The chips are hidden once
`pendingFinalization` exists. A tap asks first when `draftEdited` is true, because a switch throws
the edits away. Then:

1. `requestKindSwitch(kind)` **writes `pendingKindSwitch` and awaits the write.** No request yet.
2. The `SwitchKind` screen replaces the draft screen and calls `switchKind()`.
3. A draft comes back → store it, clear `vocabularySelection`, `pendingKindSwitch` and `draftEdited`
   in the same write → route to `Draft` or `ChooseWord`.
4. `KIND_NOT_FOUND` → clear `pendingKindSwitch` only. The server did not switch, so the old draft is
   still valid. Back to that draft's screen, with a message.
5. `ANALYSIS_NOT_FOUND` → clear the flow, delete the cached file, Home with a message.
6. Any other failure → **keep `pendingKindSwitch`.** The server may or may not have switched. Try
   again and Resume send the same request, and the server answers a repeated switch with no second
   model call.

Step 1 is the same idea as step 4 of the calendar confirm: write down what is about to happen, so
a lost answer cannot leave the app and the server on different kinds.

**Reject** — delete the pending Android event if any → cancel the draft → delete the cached file →
reset.

**Restore on launch** — read the flow from DataStore and resume: no analysis → `Preview`; calendar
analysis → `Draft`; vocabulary analysis with a selection → `Draft`; without one → `ChooseWord`. An
analysis with a `pendingKindSwitch` → `SwitchKind`, checked before the others.

## Pure logic to port

Each of these is Kotlin-in, Kotlin-out with a JUnit suite ported from its Jest counterpart.

| From `expo/src/lib/` | To | Note |
|---|---|---|
| `calendar-datetime.ts` | `core/common/CalendarDateTime.kt` | Duration, labels, minute shifting. Re-expressed on `java.time`. |
| `calendar-draft-validation.ts` | `core/common/CalendarDraftValidation.kt` | Field errors keyed by `CalendarField` |
| `vocabulary-card-validation.ts` | `core/common/VocabularyCardValidation.kt` | `term` + `definition` required |
| `candidate-highlighting.ts` | `core/common/SentenceSegmentation.kt` | Ported with the offsets map intact. Kotlin's `lowercase()` is not length-preserving either (Turkish `İ` → `i` + combining dot), so a lowered index cannot slice the original. |
| `library-grouping.ts` | `core/common/LibraryGrouping.kt` | Search text, filter, two-bucket grouping. `countByKind` is **not** ported — nothing in Expo calls it |
| `saved-item-display.ts` | `feature/library/ui/SavedItemDisplay.kt` | Title/subtitle per item kind. `savedItemHref` has no counterpart: navigation is a callback, and `RemnaNavDisplay` builds the destination |
| `saved-items.ts` | `core/common/SavedItems.kt` | Merge both kinds, newest first |
| `persisted-flow.ts` | `core/datastore` | Keep the **cross-field** rules: a vocabulary flow never carries `pendingFinalization`; a calendar flow never carries a selection. Dropping a stale draft is safe — the server purges within 24 h. |

`flow-storage.ts`'s v1→v2 legacy migration is **not** ported: a fresh install has no legacy data.

## Platform integration

| Concern | Approach |
|---|---|
| Share Sheet | `ACTION_SEND` + `image/*` on `MainActivity`, `singleTop`, handled in `onNewIntent`. Exactly one image; PNG/JPEG/WebP only, else an explanatory message. |
| In-app picker | Photo Picker (`PickVisualMedia`) — no storage permission. |
| Staging | Copy the `content://` into cache before upload; a URI grant does not survive process death. Delete on reject, finalize, or replacement. |
| Calendar read | `CalendarContract.Calendars` — writable, visible, synced only; primary first. |
| Calendar write | Insert event + reminder, keep the returned event id. |
| Calendar delete | Delete by event id; a missing event is success, not an error. |
| Open in calendar | `ACTION_VIEW` on the event uri. |
| Permissions | `READ_CALENDAR`/`WRITE_CALENDAR` requested at confirm time, with a rationale. **Denial UX is undefined — see open questions.** |
| AnkiDroid | Its content provider (`com.ichi2.anki.flashcards`), called from `core/data/anki/ContentProviderAnkiDroid.kt` with no library. Permission `com.ichi2.anki.permission.READ_WRITE_DATABASE`, asked at run time, and a `<queries>` entry for `com.ichi2.anki`. See "Anki" below. |
| Export | `LocalClipboard` for Copy, `ACTION_SEND` with `text/plain` for Share. No manifest entry is needed. |
| Screenshots | `ImageRequest.httpHeaders` attaching `x-remna-screenshot-token`, disk cache off (`core/ui/ScreenshotImage.kt`). Coil 3 sets a per-request header, so the custom fetcher this row used to call for is not needed. The token arrives with each single-item read and rotates. |

## Anki

Added in step 2. There is no Expo counterpart.

- **Where the code is.** `core/domain/anki` has the interfaces (`AnkiDroid`, `AnkiPreferences`,
  `AnkiAutoSend`). `core/data/anki` has the provider calls and the pure rules of the "Remnas" note
  type. `core/ui/anki` has the UI and one `AnkiViewModel`. It is in `core/ui` because two features
  use it (the word review in `draft`, the word screen in `library`), and no feature imports another
  feature. It is the first ViewModel in `core/ui`.
- **Four states.** `AnkiDroid.availability()` answers `NotInstalled`, `ApiOff`, `PermissionNeeded` or
  `Ready`. It is read again on every resume and never kept. `ApiOff` is AnkiDroid's own setting
  "Enable AnkiDroid API": Android then shows no provider, the same as with no AnkiDroid.
- **Only AnkiDroid itself is trusted.** An authority and a permission name are only text, and
  another app can declare both while AnkiDroid is not installed. `availability()` answers
  `NotInstalled` unless the provider is in the package `com.ichi2.anki`, the permission is defined
  by that package, and its level is "dangerous" (the user must allow it). Every provider call
  goes through `availability()` first.
- **The permission is asked only in `PermissionNeeded`.** Without AnkiDroid, Android does not know
  the permission and refuses it with no dialog. The app would read that as "blocked".
- **A send is two writes.** `SavedItemsRepository.sendToAnki` adds the note, then calls
  `PUT /items/{id}/anki-note`. It runs in `NonCancellable`, so Back during a send cannot stop it
  half way. If the second write fails, the next send finds the note by its word and links it. A
  send never adds a second note for the same word.
- **Save, then send.** The review screen saves the word as before. With the switch on it writes the
  item id to `AnkiAutoSend`, a mark in memory. The word screen that opens takes the mark and sends.
  No navigation key carries this. If Android stops the app in between, the mark is gone and the
  word screen shows "Send to Anki".
- **The note type.** Remnas looks for it by the remembered id, then by the name "Remnas". It must
  have all six fields. Remnas never changes a note type that exists. Values go in by field name,
  so a note type the user reordered still works.
- **What stays on the phone.** The deck, the switch value and the note type id are in
  `remna_preferences`. Sign-out keeps them.
- **A note can go away.** The word screen asks AnkiDroid if the note still exists, when the word
  loads and on every resume. Only a clear "no" brings "Send to Anki" back. A failed check keeps
  "In Anki".
- **Texts name no button that is not there.** The shared network texts end with "tap Retry", and
  the Anki action has no Retry button. `AnkiNotice` shows its own text for those errors.
- **Checked on a device** on 2026-10-11: AnkiDroid 2.25.1, Android 17 (API 37). The permission
  dialog also works when Remnas was installed before AnkiDroid. `ContentProviderAnkiDroidTest`
  needs AnkiDroid opened once and
  `adb shell pm grant com.dong.remnas.debug com.ichi2.anki.permission.READ_WRITE_DATABASE`. It
  deletes its notes, but it leaves the "Remnas" note type in AnkiDroid.

## Design system port

`expo/src/constants/theme.ts` → `core/designsystem/theme/RemnaColors.kt`, `RemnaTheme.kt`,
`RemnaType.kt`. Radii 14/22/28/999; control heights 52/46/44/38. Light only, dynamic color off.

- Colors: the Harbor Blue palette. The user chose it on 2026-10-05. It replaces the indigo hex
  values from the Expo theme. The token names are the same.
- Shadows: five presets. `Card`, `Chip`, `Floating` and `Fab` come from the Expo theme. `Button`
  is new: a Primary-tinted shadow under the filled button.

Primitives from `expo/src/components/ui/`: `Button`, `IconButton`, `Card`, `Chip`, `FormField`,
`DateTimeField`, `DetailRow`, `ListRow`, `ScreenHeader`, `SectionLabel`, `TypeBadge`, `EmptyState`,
`Icon`, plus `FloatingNavBar` — **the one primitive that is not a 1:1 port**, see the divergence
list above. Each gets a `@Preview`. Shadows are the known trap — Compose
`shadow()` renders differently from RN `boxShadow`; match visually against the running Expo app
rather than by translating numbers.

## Risks and open questions

**Answered on 2026-09-13/14, kept here because the reasoning is the specification:**

1. ~~**Calendar permission denied**~~ — the confirm is **blocked**, and no Remnas item is ever saved
   without a real event behind it: an item claiming an event exists when it does not is worse than a
   confirm that waits. The draft screen swaps its calendar section for a card naming the reason, with
   **Try again**, or **Open settings** once `shouldShowRequestPermissionRationale` reports that
   Android will no longer show the dialog. Copy in `calendar_permission_*`.

1b. **M2's other divergences from Expo**, all approved rather than inferred:
   - **One-tap confirm.** Expo's first tap says `Continue` and only requests the permission and loads
     the calendar list — it saves nothing despite looking like the button that does. Here the
     permission is requested as the screen opens, the chips are on screen from the start, and the
     button always means what it says. The `Continue` label is gone; `Create event` and `Retry
     saving` remain.
   - **Timezone picker.** A searchable bottom sheet — half height, dragged to full — over Expo's
     free-text IANA box. Matching covers words *and* numbers (`ho chi`, `gmt+7`, `+07:00`, `7`).
   - **Discard asks; Back does not.** Discard is the only control that destroys anything, so it
     confirms. Back leaves the flow intact and Home offers **Resume draft**, so it needs no dialog —
     and every edit is persisted immediately (`updateCalendarDraft`) to make that true.
   - **Expired drafts are pruned silently at app start.** Nothing of the user's existed, so nothing
     is explained.
   - **An expired draft with a calendar event asks the server first** (changed 2026-09-15). Prune
     sends the idempotent finalize. If the item is saved, the event stays and the user sees "Your
     last event finished saving." If the server answers `ANALYSIS_NOT_FOUND`, the event is deleted
     and the user is told once. With no answer, nothing changes until the next start.
     - Why: finalize can work on the server while the response is lost. The local `expiresAt` is
       then old, and deleting on it removed the event of a saved item.
     - A delete that fails (a calendar permission that has gone) is reported as itself: the flow is
       still cleared, and the user is asked to remove the event, because Remnas has just thrown away
       the only copy of its id.
   - **The form is read-only once the event exists** (added 2026-09-16). Finalize saves the draft
     the server reserved, so an edit after that point changes nothing. The fields, the pickers and
     the calendar chips are disabled, validation stops gating **Retry saving**, and Discard is the
     way to change anything.
   - **After a save the user lands Home** with a snackbar naming the calendar, rather than on the
     calendar detail screen Expo opens — that screen is M3.
   - **The nav bar is a capsule plus a separate action button** (added 2026-09-16). Expo draws one
     68dp full-width pill: two tabs carrying an icon *and* a label, a soft pill behind the active
     one, and the screenshot action as a 56dp disc between them. Compose draws a 56dp icon-only
     capsule with the disc beside it, and `RemnaNavBarClearance` drops from 108dp to 92dp.
     - Why: two destinations do not need a full-width bar with labels, and the action repeated the
       **Choose screenshot** button already in Home's hero card. Splitting the two says what each
       one is — the capsule moves you, the disc does something.
     - The labels stay as `contentDescription`, so TalkBack still reads "Home" and "Library".
     - The disc keeps `RemnaColors.Primary` and `RemnaShadows.Fab`. The reference the user picked
       (Linear Mobile) uses a white button there because it opens search; this one is the action
       the app exists for.

1c. **M4's divergences from Expo**, all approved rather than inferred (2026-09-16):
   - **The review card has its own destination.** Expo puts both cards behind `/draft` and picks by
     `analysis.kind`. Compose has `Draft` for calendar and `ReviewWord` for vocabulary, plus
     `ResumePoint.ReviewWord` so Resume opens the right one.
     - Why: one key draws one screen. Sharing the key would need a composable that reads the
       repository before it knows what to draw.
   - **Word choice shows a chip only for a word that is not in the sentence.** Expo lists every
     candidate as a chip as well, so each word is on screen twice. `segmentSentence` already returns
     `unmatched` for exactly this, and Expo computes it and never uses it.
   - **A tappable word is a real tap target, not a text span.** The sentence is a `FlowRow` of word
     tokens. Each candidate is its own `Box` with a content description, so TalkBack reads it and a
     test can find it by name.
   - **Both kinds land on the item's detail screen after a save.** M2 sent calendar to Home because
     the detail screen was M3; that reason is gone. The back stack is cleared to Home first, so Back
     from the detail screen goes Home instead of into a flow that no longer exists.
   - **Discard asks on both vocabulary screens**, with the same dialog the draft screen uses. Expo
     discards on the tap. Back still does not ask.
   - **Lowercasing for the highlight is root-locale.** Expo uses `toLocaleLowerCase`, so a Turkish
     phone folds `I` to `ı` there and stops matching English words. Root locale answers the same way
     on every device.
   - **Compose UI tests exist now** (reversing the M2/M3 decision, at the user's request). See the
     testing section of `CLAUDE.md`.

**Answered on 2026-09-09, kept here because the reasoning is the specification:**

2. ~~**No network / backend unreachable**~~ — the Expo copy ("Cannot reach the local Remna backend.
   Keep this screen open and retry.") names an implementation detail and does not say what to do, so
   it was replaced. Every failure message now names the cause **and** the next action, and the two
   no-response cases stay distinct: `error_offline` for airplane mode, `error_unreachable` for a
   backend that is not answering. All of them live in `res/values/strings.xml`.
3. ~~**Confirm-dialog copy**~~ — approved wording is `replace_title` / `replace_body` /
   `replace_body_with_event` / `replace_confirm` / `replace_keep`. The `_with_event` variant is the
   one that matters and is **not reachable until M2**, because nothing before it writes a
   `pendingFinalization`.

**Known and accepted:** no thumbnails in the library list (list reads issue no screenshot token);
the ~125 s analyze wait is a real user-facing wait
with no progress signal beyond a spinner, exactly as today; **the library list has no paging** —
the backend returns every saved item in one array and adding paging later is a breaking change to
that shape, which is survivable while the backend is a local single-user one.

## Auth

Android client for `nestjs-backend/docs/auth-contract.md`, rollout steps 2 and 3. Sign in is a
launch gate (decided 2026-10-10): every product route needs an access token, so a signed-out user
sees the Sign in screen first and Home opens only when a session exists. Home shows the email
and **Sign out**.

Built:

- Screens from the approved mockup: Welcome (email first), Enter password, Create password, Enter
  code (signup / login / reset), This email uses Google, New password. Copy is in
  `res/values/strings.xml`.
- `POST /auth/*` with `X-Remna-Device-Id` (a UUID created once in DataStore). Session handling:
  refresh token encrypted with an Android Keystore AES/GCM key, access token in memory, user kept
  so Home can show the email. Single-flight refresh. `401 UNAUTHENTICATED` refreshes once and
  retries once; `401 INVALID_REFRESH_TOKEN` deletes the tokens. Other refresh failures keep the
  token. Startup refreshes when a token is stored.
- Password sign-up, login, and reset save the password with Credential Manager
  `CreatePasswordRequest`. Google uses `GetSignInWithGoogleOption`, then `GetGoogleIdOption`, with
  `serverClientId` from `local.properties` key `remna.googleWebClientId` (BuildConfig, empty
  default). An empty id shows that Google sign-in isn't configured.
- Auth error codes are mapped once in `core/data/network`.
- Ownership (rollout step 3). The product OkHttp client sends the access token:
  `BearerInterceptor` adds it, and `TokenAuthenticator` refreshes once and retries once on a
  `401`. Both read the token through `AccessTokenProvider`, which the auth repository implements,
  so product routes and `GET /me` share one single-flight refresh. Coil uses the same client, so
  the screenshot route sends the token too. The auth routes use the `@PlainClient` client, which
  sends no token.
- Sign-in gate. `RemnaSessionGate` shows `AuthNavDisplay` (its own back stack, starts at Welcome)
  while signed out and `RemnaNavDisplay` while signed in. A screenshot shared while signed out
  waits in the Activity and intake runs after sign-in.
- When a session ends, `SessionViewModel` deletes that user's local data: the library list in
  memory, and the draft in DataStore with its cached screenshot and its pending Android event
  (`AnalysisFlowRepository.discardLocal()`). The draft on the server is not cancelled, because
  there is no token any more; the server deletes it within 24 hours.
- Three rules keep one user's data away from the next user of the same phone:
  - A list request that answers after `SavedItemsRepository.clear()` is not published.
  - `TokenAuthenticator` sends a request again only with a token of the user who sent it first.
    The access token carries its `userId` for this (`AccessToken`).
  - `RemnaSessionGate` clears Coil's memory cache when the session ends. Screenshots are never on
    disk.
- Known limit: a screenshot shared while signed out waits in the Activity, in memory. It is lost
  if Android destroys the Activity or the process before sign-in ends.

Still open:

- **Google client id setup.** Create the OAuth web client and the Android client (package + SHA-1)
  and put the web client id in `android/local.properties` as `remna.googleWebClientId`. Nothing in
  the repo hardcodes it.
- **Delete account.** The backend has `DELETE /me`. The app has no action for it yet. Google
  Play requires one before release.
- **Onboarding.** Undecided how this flow relates to a future onboarding Welcome. They are not the
  same screen.

