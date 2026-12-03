# Remnas Android migration plan

Rewrite of the Expo app as a native Kotlin / Jetpack Compose app against the same backend.
Conventions, decisions and working agreement live in `CLAUDE.md`; this file is the build order.

**Parity reached at M4 (2026-09-16), and both post-parity jobs are done.** The landing page moved to
`../landing/`; `../expo/` was deleted. Every `expo/src/...` path below still names a real file — read
it with `git show expo-parity:<path>`.

**Not in scope:** iOS, dark mode, offline support. Firebase Analytics is in scope
since 2026-10-31; the approved tracking plan and setup are in `docs/firebase-analytics.md`.
Firebase Crashlytics is in scope since 2026-11-17; see `docs/firebase-crashlytics.md`. The release build
for Google Play is in scope since 2026-10-14 (see "Remnas Pro"). Authentication UX is in scope as of the Auth section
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
| **M5** | Onboarding | Three intro pages before Sign in, a sample picker, a demo with a progress header, the share guide, and the Home checklist. See "Onboarding" below. Built 2026-10-11, on top of the sign-in gate. An older version from 2026-09-23 (commit `0364eb2`) was never merged; this one replaces it. |

M0–M3 is the shipped Calendar flow. M4 was the flow still in progress in Expo, so its differences
were each approved with the user rather than inferred; they are in the divergence list below.

## Package layout

```
com.dong.remna
├── core
│   ├── common          # dispatchers, formatters, ported pure logic
│   ├── data
│   │   ├── analysis    # AnalysisFlowRepository, RemnaApi, DTOs, mappers
│   │   ├── network     # ApiCall, DomainError mapping, OkHttp/Retrofit modules
│   │   ├── onboarding  # AndroidSampleScreenshots (draws the two samples)
│   │   ├── usage       # DefaultUsageRepository: the scans of this week, in memory
│   │   ├── feedback    # DefaultFeedbackRepository
│   │   └── billing     # PlayBilling, GooglePlayBillingGateway, CurrentActivity in src/main;
│   │                   #   FakeBilling, DevApi in src/debug. Only the Hilt module differs per build
│   ├── datastore       # AnalysisFlowDataStore, SelectedCalendarDataStore, OnboardingDataStore
│   ├── designsystem    # theme/ + components/ (the ported ui/ primitives)
│   ├── domain          # models, repository interfaces
│   └── ui              # shared composables: screenshot loading, the kind stickers, Peek,
│       │               #   the demo header
│       ├── anki        # the Anki switch, "Send to Anki", the deck sheet, and their one ViewModel
│       ├── calendar    # the calendar permission request: the event draft and the item screens
│       └── handoff     # turns a `HandOff` into an Intent and starts the other app
├── feature
│   ├── intake          # Preview screen, photo picker, share-intent handling
│   ├── draft           # Calendar draft, vocabulary card, word choice, and the review screens of
│   │                   #   a place, a contact, a task, a reminder and a note
│   ├── library         # Home, Library, the seven detail screens, the Home checklist
│   ├── onboarding      # intro, sample picker, share guide, the root OnboardingViewModel
│   ├── profile         # the Profile tab, User settings, Help & feedback
│   └── subscription    # the paywall and the limit sheet
└── navigation          # Nav3 back stack, destinations
```

`AnalysisFlowRepository` lives in `core/data/analysis`, not in a feature: intake, draft **and** Home
(its resume affordance) all read it. Same reasoning Monee applies to its write coordinators.

## Screen inventory

| Expo route | Compose destination | Feature | Notes |
|---|---|---|---|
| `app/index.tsx` | `Home` | library | The screenshot card with the resume affordance, "Up next" or the newest items, the Library tiles. Not a port any more since 2026-10-13: see "Home" below |
| `app/library.tsx` | `Library(focusSearch, filter)` | library | Search, one filter chip per kind in a row that scrolls sideways, day grouping. `filter` is the chip that is chosen when the list opens: a Library tile of Home sets it |
| `app/preview.tsx` | `Preview` | intake | Confirm before anything is uploaded |
| `app/draft.tsx` | `Draft` | draft | Calendar card or vocabulary card by `analysis.kind` |
| `app/choose-word.tsx` | `ChooseWord` | draft | Vocabulary only |
| — | `SwitchKind` | draft | **No Expo route.** The wait while a draft moves to another kind. Added in step 1b. |
| — | `ReviewPlace` | draft | **No Expo route.** Name, address, note. "Choose a different place" opens a sheet. Added in step 3. |
| — | `ReviewContact` | draft | **No Expo route.** Name, company, job title, one field per phone and per email. Added in step 3. |
| — | `PlaceItemDetail(id)` | library | "Open in Maps". Added in step 3. |
| — | `ContactItemDetail(id)` | library | "Add to Contacts". Added in step 3. |
| — | `ReviewTask` | draft | **No Expo route.** Title, due date, due time, note. "Remove the due date" clears both. Added in step 4. |
| — | `ReviewReminder` | draft | **No Expo route.** Title, date, time, note. Says "This time has passed" and still saves. Added in step 4. |
| — | `TaskItemDetail(id)` | library | "Add to calendar" (only with a due date), then "Open in calendar"; "Send to a to-do app". Added in step 4. |
| — | `ReminderItemDetail(id)` | library | "Add to calendar", then "Open in calendar"; "Send to a reminder app". Added in step 4. |
| — | `ReviewNote` | draft | **No Expo route.** Title, text, one field per link, and one empty link field when the note has none. No list of candidates. Added in step 5. |
| — | `NoteItemDetail(id)` | library | The text can be selected. A tap on a link row opens the browser; "Send to a notes app". Added in step 5. |
| `app/calendar-item/[id].tsx` | `CalendarItemDetail(id)` | library | |
| `app/vocabulary-item/[id].tsx` | `VocabularyItemDetail(id)` | library | |
| `app/handle-share.tsx` | — | — | **No destination.** Intent handling in `MainActivity` resolves straight to `Preview`; `+native-intent.ts` and the redirect screen disappear. |
| `app/index.web.tsx` | — | — | Landing page. Left with the Expo app and lives in `../landing/`. |
| — | — | onboarding | **The intro has no destination.** `IntroScreen` shows before Sign in, and the back stack exists only for a signed-in user. `RemnaSessionGate` shows it. |
| — | `Profile` | profile | **No Expo route.** The third tab: the account, the Pro banner, the scan usage, and the rows. See "Remnas Pro" below |
| — | `UserSettings` | profile | **No Expo route.** The name, the email, the sign-in method, Sign out, Delete account. Added on 2026-10-14 |
| — | `Feedback` | profile | **No Expo route.** Help & feedback: one message of 1 to 2,000 characters. Added on 2026-10-14 |
| — | `Paywall` | subscription | **No Expo route.** The two plans of Remnas Pro. Added on 2026-10-14 |
| — | `SamplePicker(fromChecklist)` | onboarding | New in M5. After the first sign-in, and the checklist's "Try a sample" row |
| — | `ShareGuide(demo)` | onboarding | New in M5. The last step of a sample demo, and the checklist's share row |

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
- `PlaceDraft(candidates, selected)` and `ContactDraft(candidates, selected)` — 1 to 5 `PlaceCard`
  or `ContactCard`, the main one first. `selected` is the card on the review screen; the server
  does not send it. An edit replaces the selected card, so the chosen card and the edits are
  inside the draft and need no slot of their own in the flow.
- `TaskDraft(candidates, timeZone, selected)` and `ReminderDraft(candidates, timeZone, selected)` —
  the same, with the time zone of the phone at the analysis. The dates and times in the cards are
  wall-clock strings in that zone. A reminder card can miss its date or time; the user adds them.
- `NoteDraft(title, text, links)` — one note per screenshot, so no candidates and no `selected`.
  It is also the wire shape of the draft. A note needs a text or a link, and the title can be
  null. `NoteField.Link(index)` names a link row, like `ContactField.Phone(index)`.
- `PersistedFlow(pendingScreenshot, analysis, vocabularySelection, pendingFinalization,
  pendingKindSwitch, draftEdited, sample)`.
- `ScanUsage(plan, used, limit, resetsAt)` — the scans of this week, as `GET /me/usage` answers.
  `Plan` is `Free` or `Pro`. `left` is never below 0.
- `PlanOffer(id, price, pricePerMonth, trialDays)` — one plan of the paywall. The prices are text
  from `Billing.offers()`. The app builds no price.
- `AuthUser` has `displayName`, 1 to 50 characters or null. It is in every session body.
- `HandOff` — what another app gets from a saved item, as plain values: `CalendarEvent(eventId)`,
  `MapSearch(query)`, `NewContact(name, company, jobTitle, phones, emails)`, `ShareText(text)`,
  `OpenLink(url)`. `SavedItem.handOff()` builds it. A note gives its share text
  (`noteShareText`: title, text, then each link the text does not show). `openLinkOf(link)`
  builds `OpenLink` and answers null for a value that is not a web link (`isLink` in
  `core/domain/note/NoteLink.kt`, the same rule as `note.schemas.ts`). A word has none: it goes to AnkiDroid with its own code. A task
  and a reminder give their calendar event once they have one; their share text comes from
  `shareText(title, whenLine, note)`, because the line that says when is in the words of the app.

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
| Finalize (place) | same path, body is `{name, address, note}` as the user reviewed them |
| Finalize (contact) | same path, body is `{name, company, jobTitle, phones, emails}`. The rows go as the screen has them, also an emptied one: the server drops it, and names a wrong row as `phones.1`. |
| Typed term | `POST("analyses/{id}/selection")` with `{term}` → draft with `selectedTerm` set |
| Switch kind | `POST("analyses/{id}/kind")` with `{kind, context}` → the analyze draft envelope, on the new kind. Through the analyze client: the model can run. |
| Cancel | `DELETE("analyses/{id}")` — treat 404 as success |
| Items | `GET`/`DELETE` on `items[/{id}]` — every kind in one list; the envelope's `kind` picks the DTO |
| Link an Anki note | `PUT("items/{id}/anki-note")` with `{noteId}` → 204, no body. Vocabulary only. No item comes back on purpose: an item answer rotates the screenshot token the open word screen still uses. |
| Finalize (task, reminder) | same path as the other finalize calls, body `{title, dueDate, dueTime, note}` or `{title, date, time, note}`. The server adds the time zone of its draft. |
| Link a calendar event | `PUT("items/{id}/calendar-event")` with `{eventId}` → 204, no body. Task and reminder only, for the same reason as the Anki link. |
| Scan usage | `GET("me/usage")` → `{plan, used, limit, resetsAt}`. `plan` is `free` or `pro`. `resetsAt` is the next Monday 00:00 UTC. |
| Feedback | `POST("feedback")` with `{message, category, appVersion, osVersion}` → 204, no body. `400 INVALID_FEEDBACK` with `fieldErrors.message` or `fieldErrors.category`, `429 RATE_LIMITED`. |
| Display name | `PATCH("me")` with `{displayName}` → the user. In `AuthApi`, with the token by hand, like `GET /me`. A null value removes the name, so the key is always sent. `400 INVALID_DISPLAY_NAME` with `fieldErrors.displayName`. |
| Register a purchase | `POST("billing/google/purchases")` with `{purchaseToken}` → `{plan}`. Idempotent. `400 INVALID_PURCHASE`, `409 PURCHASE_OF_ANOTHER_ACCOUNT`, `409 PURCHASE_PENDING`, `503 BILLING_UNAVAILABLE`. Only `PlayBilling` calls it. |
| Change the plan (debug) | `PUT("dev/plan")` with `{plan}` → 204. `DevApi` is in `src/debug` only, and only `FakeBilling` calls it. |

`context` is `{now, timeZone, locale}` — ISO-8601 with offset, IANA zone, BCP-47 locale. An
onboarding sample adds `"sample": true` to the context of Analyze, so the server counts no scan for
it. The key is not sent for a real screenshot (`AnalysisContextDtoTest`).

Analyze and Switch kind answer `429 SCAN_LIMIT_REACHED` when the user has no scan left this week.
See "Remnas Pro" below.

**Two client-level details that will bite if missed.** OkHttp's default read timeout is 10 s and
analyze can block ~125 s, so analyze needs its own derived client with a raised read timeout — do
not raise it globally. And the analyze call goes behind a repository, because it may later change
to submit+poll or a split upload (`../nestjs-backend/CLAUDE.md`).

Errors: `{code, message, fieldErrors?}` → `DomainError`, mapped once in `core/data/network`.
`UNSUPPORTED_SCREENSHOT` is a normal outcome the UI explains, not a crash. `fieldErrors` maps onto
the draft form fields.

The "Nothing to save in this one" screen (`UNSUPPORTED_SCREENSHOT` and `UNREADABLE_SCREENSHOT`)
has a row above its buttons since 2026-11-10 (tester feedback, option B):

- "No scan used. 2 of 3 scans left this week." The server gives the scan back for both codes.
- Only "No scan used." while the usage is not loaded.
- Known case: the server keeps the AI call (cap: 3 × the scan limit per week). The call that hits
  the cap can show "No scan used. 0 of 3 scans left this week." This is true, but it can confuse.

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

**Confirm a place or a contact** — one finalize with the card on the screen, clear, delete the
cached file, like a word. The review screen stores the whole draft on every edit and on every
choice of another candidate (`updatePlaceDraft`, `updateContactDraft`). The draft counts as edited
only when a card changed: choosing another candidate is not an edit, so a kind switch after it asks
no question.

**Confirm a task or a reminder** — the same as a place: one finalize, and nothing on the device.

**Add a task or a reminder to the calendar** — added in step 4, from the saved item, not at Save.
`SavedItemsRepository.addToCalendar` writes the event into the calendar events use (the remembered
one, else the primary one), with an alert at the start. Then `PUT items/{id}/calendar-event`. If
that request fails, the event that was just written is deleted, so no event is left that Remnas
cannot find. An item whose event still exists is not written again. A task with only a due date is
an all-day event with no alert; a task with no due date has no event. The item screen checks the
event when it opens and when the user comes back (`checkCalendarEvent`): an event the user deleted
in the calendar brings "Add to calendar" back. A delete in Remnas deletes the event first, like a
saved event.

**Switch kind** — added in step 1b. The draft screens show kind chips (`KindSwitcher`): the kinds in
`alternativeKinds` are chips, every other kind is behind "More". The chips are hidden once
`pendingFinalization` exists. A tap asks first when `draftEdited` is true, because a switch throws
the edits away. Then:

1. `requestKindSwitch(kind)` **writes `pendingKindSwitch` and awaits the write.** No request yet.
2. The `SwitchKind` screen replaces the draft screen and calls `switchKind()`.
3. A draft comes back → store it, clear `vocabularySelection`, `pendingKindSwitch` and `draftEdited`
   in the same write → route to the first screen of the new kind (`draftDestination()` in
   `RemnaNavDisplay`).
4. `KIND_NOT_FOUND` → clear `pendingKindSwitch` only. The server did not switch, so the old draft is
   still valid. Back to that draft's screen, with a message.
5. `ANALYSIS_NOT_FOUND` → clear the flow, delete the cached file, Home with a message.
6. `SCAN_LIMIT_REACHED` → clear `pendingKindSwitch` only, like `KIND_NOT_FOUND`. The server did
   not switch, and the same request gets the same answer until the week ends. Back to that draft's
   screen, with the limit sheet. Added on 2026-10-14.
7. Any other failure → **keep `pendingKindSwitch`.** The server may or may not have switched. Try
   again and Resume send the same request, and the server answers a repeated switch with no second
   model call.

Step 1 is the same idea as step 4 of the calendar confirm: write down what is about to happen, so
a lost answer cannot leave the app and the server on different kinds.

**Reject** — delete the pending Android event if any → cancel the draft → delete the cached file →
reset.

**Restore on launch** — read the flow from DataStore and resume: no analysis → `Preview`; calendar
analysis → `Draft`; vocabulary analysis with a selection → `ReviewWord`; without one →
`ChooseWord`; place analysis → `ReviewPlace`; contact analysis → `ReviewContact`; task analysis →
`ReviewTask`; reminder analysis → `ReviewReminder`; note analysis → `ReviewNote`. An analysis with
a `pendingKindSwitch` → `SwitchKind`, checked before the others. `resumePointOf` reads the draft
type in a `when` with no `else`, so a new kind does not compile until it has a resume point.

## Pure logic to port

Each of these is Kotlin-in, Kotlin-out with a JUnit suite ported from its Jest counterpart.

| From `expo/src/lib/` | To | Note |
|---|---|---|
| `calendar-datetime.ts` | `core/common/CalendarDateTime.kt` | Duration, labels, minute shifting. Re-expressed on `java.time`. |
| `calendar-draft-validation.ts` | `core/common/CalendarDraftValidation.kt` | Field errors keyed by `CalendarField` |
| `vocabulary-card-validation.ts` | `core/common/VocabularyCardValidation.kt` | `term` + `definition` required |
| `candidate-highlighting.ts` | `core/common/SentenceSegmentation.kt` | Ported with the offsets map intact. Kotlin's `lowercase()` is not length-preserving either (Turkish `İ` → `i` + combining dot), so a lowered index cannot slice the original. |
| `library-grouping.ts` | `core/common/LibraryGrouping.kt` | Search text, filter, two-bucket grouping. `countByKind` was added on 2026-10-13 for the Library tiles of Home. Expo has it and never calls it |
| — | `core/common/UpcomingItems.kt` | **No Expo counterpart.** The rows of Home's "Up next". Added on 2026-10-13 |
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
| Open another app | One launcher, `Context.open(handOff)` in `core/ui/handoff`. It tries the intents of a `HandOff` in order and answers false when no app takes one; the item screen then shows "No app on this phone can open this." The start is inside `try`, so no `<queries>` entry is needed. The screen starts the app with the Activity, not with the application. |
| Open in calendar | `HandOff.CalendarEvent`: `ACTION_VIEW` on the event uri, in a new task. |
| Open in Maps | `HandOff.MapSearch`: `geo:0,0?q=<name, address>`, then a Google Maps web search for a phone with no map app. The query is percent-encoded with `%20` for a space. Both in a new task. |
| Add to Contacts | `HandOff.NewContact`: the "new contact" form (`ContactsContract.Intents.Insert`), with up to three phones and three emails. No permission. No new task and `finishActivityOnSaveCompleted`, so the user is back in Remnas after Save. Remnas cannot know if the contact was saved. |
| Send to a to-do or reminder app | `HandOff.ShareText`: `ACTION_SEND` with `text/plain` inside `Intent.createChooser`, so the user picks the app every time. On a Samsung Galaxy A55 (2026-10-12): Todoist, Samsung Reminder, Notion, Samsung Calendar and Samsung Notes take it. |
| Send to a notes app | `HandOff.ShareText` again, with the title, the text and the links of the note. |
| Open link | `HandOff.OpenLink`: `ACTION_VIEW` with `CATEGORY_BROWSABLE`, in a new task. Only `http` and `https` links: `openLinkOf` refuses every other value, also one that is in the database. |
| Add to calendar (task, reminder) | A direct write with `CalendarContract`, like a saved event, and the same two permissions, asked when the user taps the button. An all-day event has `ALL_DAY = 1`, starts at midnight UTC and has the zone `UTC`. `eventExists` reads one event and skips one marked `DELETED`. |
| Permissions | `READ_CALENDAR`/`WRITE_CALENDAR` requested at confirm time, with a rationale. **Denial UX is undefined — see open questions.** |
| AnkiDroid | Its content provider (`com.ichi2.anki.flashcards`), called from `core/data/anki/ContentProviderAnkiDroid.kt` with no library. Permission `com.ichi2.anki.permission.READ_WRITE_DATABASE`, asked at run time, and a `<queries>` entry for `com.ichi2.anki`. See "Anki" below. |
| Export | `LocalClipboard` for Copy, `ACTION_SEND` with `text/plain` for Share. No manifest entry is needed. Preview and selectable separator added 2026-10-31; see below. |
| Screenshots | `ImageRequest.httpHeaders` attaching `x-remna-screenshot-token`, disk cache off (`core/ui/ScreenshotImage.kt`). Coil 3 sets a per-request header, so the custom fetcher this row used to call for is not needed. The token arrives with each single-item read and rotates. |

## Vocabulary export

Updated 2026-10-31 (option A approved): the library export bottom sheet shows Tab, Comma and
Custom chips above a scrollable text preview, with Copy and Share below. Both actions receive
exactly the preview text. All saved words are snapshotted when opening, independent of search or
filter; one word per line, term and definition only, in library order.

- Tab is the first-install default. Separator choice and the last valid custom character are
  stored in the device preferences DataStore for later openings and app restarts.
- Custom accepts one Unicode character, including a space or supplementary character, without
  control characters or line breaks. Empty or multiple-character input shows validation, clears
  the preview and disables Copy/Share. Invalid input is never persisted; reopening uses the last
  valid format.
- Existing cell sanitization stays in place. A separator already present in a term or definition
  is kept; fields are not CSV-quoted (user decision). Words are still separated by newline boundaries.
- The existing export size limit is checked against the current formatted text. No file export
  is introduced. The preview and controls scroll on a short screen while the actions stay below.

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
- **Only AnkiDroid itself is trusted.** An authority, a permission name and a package name are only
  text, and another app can declare all three while AnkiDroid is not installed. `availability()`
  answers `NotInstalled` unless the provider is in the package `com.ichi2.anki`, the permission is
  defined by that package with the level "dangerous" (the user must allow it), and the package is
  signed with a known key. `ANKI_DROID_SIGNERS` has two: AnkiDroid's own key, which its README
  publishes, and F-Droid's key for its build. Every provider call goes through `availability()`
  first.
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
- **Text from a screenshot is only text.** It can show what another person wrote. `ankiHtml`
  writes `& < > [ ] { }` as entities before a value goes into a field, so Anki runs no script,
  plays no `[sound:]` file and reads no `[latex]` in it. A backslash becomes the full-width `＼`
  (`ankiText`), so no MathJax can start. The export (`WordExport.kt`) has the same goal for plain
  text: no cell starts a formula, no line starts with `#`, and `<`, `>`, the backslash, the `&` of
  an HTML entity and the bracket of an Anki tag become full-width signs.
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

## Onboarding

Built 2026-10-11 (M5). The user chose the flow from a drawing with three directions, and picked
direction B: explain first, then let the user try a sample.

| Question | Decision | Why |
|---|---|---|
| Where does onboarding go? | Intro, then Sign in, then the demo | A new user sees what Remnas does before the sign-in wall. The analyze API needs a token, so the real-AI demo is after sign-in |
| How does the intro look? | One full cobalt screen per page, lime button | The user did not want the two-part layout of the Sign in screen |
| Which kinds does the intro show? | All seven: event, word, place, contact, task, reminder, note | The user chose "six in the intro, two samples" on 2026-10-11. The reminder was added on 2026-10-12. The note works since step 5 (2026-10-13) |
| Which samples can the user try? | An event poster and a sentence with a new word | A sample must give a real result. Steps 3, 4 and 5 added no sample for their kinds |
| Is there a kind picker? | No | The user picks one sample, and that is the only choice |
| How does the demo get its result? | The real AI, on a sample screenshot the app draws | The existing Save and Discard code works, with no backend change |
| What does Save do for the event sample? | Creates a real Android event, on next week's Saturday | A calendar item always has an event behind it (the API requires it) |
| The demo's two choices | Discard, or Save to library | Asked for by the user on 2026-09-23 |
| The demo header | Round button, a bar with one part per step, Skip. Then a large left title, "Demo · step 1 of 3" and one sentence | Picked from options after a Mobbin search |
| Where is the demo header used? | In the demo only | Preview and Draft keep `RemnaScreenHeader` in normal use |
| How does the word demo count? | Four steps: Preview, Choose word, Review word, share guide. The event demo has three | Picked by the user |
| What does Skip do in the demo? | Discards the sample and opens Home. The share guide has no Skip | The user kept this draft |
| Where is the progress saved? | On the device, once per install | No backend change. Sign out does not reset it |

### Demo before Sign in (2026-11-25)

The GA4 funnel showed the biggest drop at Sign in (9 → 4 on 2026-11-22). The owner chose to show
value before Sign in (`marketing/3-week-test-plan.md`, 2026-11-24).

| Question | Decision | Why |
|---|---|---|
| Where is the first demo now? | Intro, then the demo, then Sign in | A user sees a result before the sign-in wall |
| How does it get its result? | Written by hand (`SampleDemoResult`), labelled "Example" | A signed-out user has no access token for the AI. The label says the AI did not read it |
| Is the demo result saved? | No. It only shows | Saving needs the backend and a token. My choice, the owner can change it |
| How long does "reading" take? | 1.5 s | A result at once looks like a still image |
| What ends the demo? | "Try it with your screenshot" or Skip. Both mark `SamplePickerDone`, and the gate opens Sign in | One milestone decides the step, so the gate needs no new state |
| What marks the checklist row? | The example result marks `SampleTried`. Skip does not | The user saw a full sample |
| Back on the result | Goes to the two samples | |

- `signedOutStep()` in `RemnaSessionGate.kt` picks the step: Intro → Demo → SignIn. Since vc11
  (2026-12-03) it is Intro → Acquisition → Demo → SignIn: see "Acquisition question and In-App
  Review" below.
- A start from the Share Sheet goes straight to Sign in.
- After Sign in, the sample picker of the first run does not show: `SamplePickerDone` is set.
  The Home checklist still opens the real-AI sample flow below.
- A phone that finished the old flow has `SamplePickerDone`, so it never sees the demo.
- The Vietnamese event result comes from `SampleChat` (`EVENT_TITLE`, `EVENT_TIME`). The word
  meaning is the string `sample_demo_word_meaning`.

The flow before 2026-11-25 (the first-sign-in part now runs only on an older install, and the
real-AI sample flow still runs from the Home checklist):

```
New install:  Intro 1 → Intro 2 → Intro 3 ──Get started or Skip──> Sign in
                                                                     │
First sign-in:  SamplePicker ─┬─ pick a sample → Preview → Draft, or ChooseWord → ReviewWord
                              │                   (each screen has the demo header)
                              │      Save or Discard → ShareGuide(demo) ──Got it──> Home
                              │      Skip in the demo header ─────────────────────> Home
                              └─ Skip or Back ────────────────────────────────────> Home

Home: checklist card "Get started" (Try a sample · Share a screenshot to Remnas · Save your
first item) until every step is done or the user taps Hide.
```

The intro and the gate:

- `RemnaSessionGate` shows `IntroScreen` to a signed-out user while `OnboardingMilestone.IntroSeen`
  is not set. Get started and Skip set it, and Sign in opens.
- A session also sets `IntroSeen`. So a user who signs out never sees the intro on this phone again.
- A start from the Share Sheet skips the intro. That user already found the main way into Remnas.
  Sign in still comes first, and the screenshot waits in the Activity.
- The gate draws nothing until the progress is read. Otherwise Sign in would show for a moment
  before the intro. A start from the Share Sheet does not wait, because it does not need the answer.
- The intro has clear system bars with white icons (`DarkSystemBars` in `core/ui`). It waits for the
  splash to end for the same reason as the Sign in screen: see `SessionGate`.
- Each picture is laid out at the size of the drawing (360dp wide) and scaled to the free space,
  so nothing is cut on a small phone at the large font size.
- The kind stickers are in `core/ui/KindStickers.kt`. The intro uses all seven. The Sign in picture
  keeps the six from its drawing, and the sample picker uses the ones that have a sample.

The demo:

- `PersistedFlow.sample` is the `SampleKind` of a sample flow. It lives in the flow, so it goes
  away when the flow is saved, discarded or replaced. A flow with no screenshot is never a sample.
  The kind is stored, not only a flag, because Preview must show three or four steps before
  anything is analyzed.
- After the analysis the step numbers come from the screen: Draft is 2 of 3, Choose word is 2 of 4,
  Review word is 3 of 4. So the numbers are still right if the AI reads the event poster as a word.
- A sample flow ends with `SampleFinished(saved)` instead of `Saved` or `Left`. The root then opens
  `ShareGuide(DemoResult(saved, steps))` instead of the saved item, and marks `SampleTried`.
- Skip sends `Left`, not `SampleFinished`. It does not mark `SampleTried`, so the checklist still
  offers "Try a sample".
- A sample is discarded without the dialog. The exception is a calendar sample whose Android event
  already exists: then the dialog must say that the event is deleted. Skip follows the same rule.
- A sample that the account saved before (for example before a reinstall) comes back from the
  server as an existing item. The demo then goes on to the share guide as "saved".
- The two buttons of a sample draft are side by side when both labels fit. They are stacked when a
  label does not fit, which happens on a 320dp phone at the large font size (`SampleActions`).
- `AndroidSampleScreenshots` draws the samples at run time. The event poster carries a date 6 to 12
  days ahead (`SampleContent.eventDate`), so a saved sample is never in the past. Both images are
  synthetic, as `CLAUDE.md` requires. Their text is the example of the landing page.

The progress:

- One boolean key per `OnboardingMilestone` in `remna_preferences`. `SessionViewModel` does not
  delete these keys when a session ends.
- `RemnaNavDisplay` shows only the page colour until the progress is read. Otherwise a new user
  would see Home for a moment before the sample picker.
- A start from the Share Sheet also skips the sample picker of the first run.
- System Back on the sample picker counts as Skip. System Back on the share guide counts as Got it.

Copy: the strings are the ones in the approved drawing. The user did not review them word by word.
`demo_word_help` and the sentence of Choose word in the demo header were not in the drawing.

Known limits:

- Every kind and app that the intro names works since step 5 (2026-10-13). The kind switch
  works since step 1b. The intro and the landing page name all seven since 2026-10-12.
- The event sample asks for calendar permission in the first minute, because Save creates a real
  event.
- Onboarding has no paywall step. The paywall opens only from the Profile tab and from the limit
  sheet: see "Remnas Pro". A sample costs no scan.

### Acquisition question and In-App Review (2026-12-03, vc11)

A new install now answers one question before the demo. The app also asks Google for a rating
popup once. The choices are in `docs/decisions/onboarding.md` (2026-12-03).

Acquisition question:

- Screen: `feature/onboarding/ui/acquisition/AcquisitionScreen.kt` and `AcquisitionViewModel.kt`.
  Text: "Where did you hear about Remnas?".
- `SignedOutStep` is `{ Intro, Acquisition, Demo, SignIn }`. The order is Intro → Acquisition →
  Demo → Sign in.
- It shows once per install. `OnboardingMilestone.AcquisitionAsked` is set (DataStore key
  `onboarding_acquisition_asked`).
- It does not show to a start from the Share Sheet (that user goes to Sign in).
- It does not show to a phone that finished the demo before vc11 (`SamplePickerDone` is set).
- Look: like the intro (cobalt, white text, pill chips, Skip at the top right).
- The user picks one answer, or Skip. The answers are shuffled each time. "Other" is always last:
  Play Store, TikTok, YouTube, Instagram, Product Hunt, Hacker News, Google search, AI chat,
  A friend, Other.
- "Other" opens an optional text field (max 200 characters) and a Continue button.
- The typed text stays on the device (`AcquisitionNoteDataStore`, key `acquisition_other_note` in
  `remna_preferences`).
- After sign-in, `SendPendingAcquisitionNote` (`core/domain/onboarding/Acquisition.kt`) sends it
  once with `POST /feedback`, category Other, prefix `[acquisition] `.
  - `PendingAcquisitionNoteViewModel` calls it in the signed-in branch of the session gate.
  - A failed send keeps the text for the next start.
- Analytics gets only the channel (see `docs/firebase-analytics.md`). It never gets the typed text.

In-App Review:

- Code: `core/domain/review/InAppReview.kt`, `core/data/review/PlayInAppReview.kt`,
  `core/datastore/ReviewPromptDataStore.kt`, `feature/review/ReviewPromptViewModel.kt`.
- After the first own saved item (not a sample), 1.5 s after the save, the app asks Google for the
  rating popup.
- It runs once per install (key `in_app_review_requested`). The app sets the flag only when the
  request succeeds. Sign out does not reset it.
- A user who saved items before vc11 is asked on the next save.
- Google decides if the popup shows, and the app cannot know. A debug build, or an app not
  installed from Play, shows no popup.
- New dependency: `com.google.android.play:review-ktx:2.0.2`, approved 2026-12-03.

## Home

Changed on 2026-10-13. The screen is not a port of the Expo Home any more. The user chose the
layout from a drawing with two options, and picked the one with the tiles ("option A").

| Question | Decision | Why |
|---|---|---|
| What does the card say? | One sentence, "Turn a screenshot into an action.", and one button | The headline was a list of the seven kinds, and it grew with every new kind. The intro pages say the same words just before the user gets to Home |
| Where are the kinds now? | In the Library tiles: "All", then one tile per kind | A new kind is a new tile, not a longer sentence. The tiles also fill the screen of a new user |
| What replaces "Recent"? | "Up next", or "Recently saved" when nothing is up next | "Recent" had the same three rows as the top of the Library tab |
| What does a section with nothing in it show? | Nothing. The section is not there | The row "Your saved items will appear here." made Home look empty |
| Is there a "See all"? | No | The "All" tile and the Library tab open the list |

The sections, in order:

- The header, and the "Get started" checklist while it shows. Both are as before.
- The screenshot card. **Resume draft** is still its second button while a flow waits.
- **Up next** — the saved events, reminders and tasks with a time that is still to come, the
  soonest first, three rows at most (`upcomingItems` in `core/common/UpcomingItems.kt`).
  - An event counts from its start. An event that has started is not in the list.
  - A task with only a due date counts for that whole day. A task with no due date is never in
    the list.
  - The second line is "Today · 7:00 PM", "Tomorrow", or the date the library shows for a later
    day. The day is counted in the zone of the item, like the time the row shows.
  - The list reads only the items saved in Remnas. It does not read the calendar of the phone, so
    it needs no permission.
  - The time is taken when Home comes into view (`HomeViewModel.refresh`). No timer runs, so a
    row can stay a little after its event started, until the user comes back to Home.
- **Recently saved** — the three newest items. Only when "Up next" is empty.
- **Library** — the tiles (`HomeLibraryGrid`). A tile has the colours of its kind (`kindTone`) and
  the number of saved items of that kind. A tile with no item shows no number.
  - A tap opens `Library(filter)`. `LibraryViewModel` takes the filter once, when it is created.
    So a chip the user taps later stays chosen after a rotation, and after Back from an item.
  - Four tiles in a row, or two when the longest word does not fit a quarter of the width. The
    words are measured, so the font size of the user and the language both count.

Known limits:

- "Up next" has no row for an event that is running, and none for a task that is overdue.
- The card keeps the soft blue of the app palette. A cobalt card with Peek was drawn as an extra
  and is not built.

## Remnas Pro

Step 1, built on 2026-10-14. It has the scan limit, the new Profile tab, the paywall screen and the
limit sheet. It has **no real payment**: Google Play Billing, the purchase check on the server and
the Play Console setup are step 2 (built, see "Step 2" below).

| Question | Decision | Why |
|---|---|---|
| Plan and price | "Remnas Pro", $4.99 per month, $29.99 per year, 7 days free on yearly only | User, 2026-10-14 |
| Limits | Free 3 scans per week, Pro 30. Both are env values on the server | The Pro limit is not final |
| What is a scan | A new screenshot with a result, and a kind switch with a result | User |
| Week | Monday 00:00 UTC to the next Monday. The app shows the moment in the zone of the phone | User |
| Onboarding samples | Free. The app sends `"sample": true` in the context | The server cannot know a sample from its bytes: the app draws the samples at run time |
| Who counts | The server. The app only shows `GET /me/usage` | A count on the phone can be wrong after a reinstall or on a second phone |
| Where do the prices come from | Only from `Billing.offers()` | The store is the one source. No price is in `strings.xml` or in a screen |
| Billing per build | `FakeBilling` in `src/debug`. Release binds `PlayBilling` (step 2). `NoBilling` was deleted | The debug app id has no product in Google Play. The fake cannot be in a release build |
| Colours | Only colours of `RemnaColors` | Project rule |

The Profile tab, from top to bottom:

- The title, then the account card: a circle with one letter, the display name when the user set
  one, and the email.
- The Pro banner, on the free plan only: "Remnas Pro", one sentence, **See plans**.
- The usage card: "2 of 3 scans left this week", a bar (`RemnaUsageBar`), "New scans on Monday,
  07:00". It shows nothing until the first load.
  - The bar fills by the scans **left**, like the text (2026-11-10, tester feedback, option A).
    The empty part is `Outline`. With no scan left, the bar is `WarningFill` with a `WarningRing`
    border, and the "New scans on…" line is bold `Warning`.
- A row group (`RemnaNavRow`): User settings, Subscription with the value "Free" or "Pro", Help &
  feedback, Leave a review.
- **Leave a review** (2026-10-31) opens the published `com.dong.remnas` listing in Google Play,
  with the web listing as a fallback when Play Store cannot open. Debug uses the same listing.
  If neither intent opens, the existing link failure message shows under the rows.
- A row group: Privacy policy (`https://remnas.app/privacy/`) and Terms
  (`https://remnas.app/terms/`). Both open in a Custom Tab (2026-11-10, tester feedback #5):
  `openCustomTab` in `core/ui/handoff`, with `androidx.browser` 1.10.0.
  - The page opens over the app. Back returns to Profile.
  - The tab shows the page title. It keeps the colors of the browser: no toolbar color is set.
  - A browser with no Custom Tabs opens the page as a normal page. If no app can open it, the
    link failure message shows under the rows.
  - Before 2026-11-10 both opened in the browser with `HandOff.OpenLink`. A link of a saved note
    still does: that is a hand-off to another app on purpose.
- The screen scrolls, and it leaves `RemnaNavBarClearance` free under the last row.
- **Subscription** opens the paywall on the free plan. On Pro it opens
  `https://play.google.com/store/account/subscriptions?sku=remnas_pro&package=com.dong.remnas`
  (step 2), because only Google Play can end a
  subscription. While the plan is not loaded, it opens the paywall.
- The usage loads again each time the tab comes into view. A failed load keeps the last value.

User settings and Help & feedback:

- `UserSettings` — a Name field with **Save**, the email, the sign-in method ("Google", "Email" or
  "Google and email"), **Sign out**, and **Delete account** at the end.
  - **Sign out** asks first (2026-11-10, tester feedback, option A): "Sign out?", "You can sign in
    again any time. Your saved items stay in your account.", **Cancel** and **Sign out**. The
    confirm button is not red, because nothing is lost (`RemnaConfirmDialog`).
  - The name is optional, 1 to 50 characters. An empty field removes it. Save is on only when the
    field differs from the saved name.
  - A name over 50 characters is refused on the phone. A name the server refuses shows the
    sentence of the server under the field.
- `Feedback` — a **Feedback type** dropdown (Bug report, Feature request, Other; default Other),
  one text field, the character count, **Send**. The request sends `category` as `bug`,
  `enhancement`, or `other`; older clients and existing feedback default to `other`.
  The field takes more than 2,000 characters: the count then turns red and Send is off, so the user
  loses no text. Both fields stay disabled while sending; a failure keeps the message and type.
  - The request adds the app version ("1.0 (1)") and the Android version ("Android 16").
  - After a success the app goes back to the Profile tab and says "Thanks. Your message was sent."
- Both screens have a back arrow and no nav bar: `navTab()` answers null for their keys.

The paywall:

- It opens from three places: the Pro banner, the Subscription row, and the limit sheet. It never
  opens by itself, and not at the first start.
- The yearly plan is first and it is selected first. The button says "Try 7 days free" for a plan
  with free days and "Subscribe" for a plan with none. The line under it says what the user pays.
- Layout "C2", chosen by the user on 2026-10-28 from rendered options: a cobalt page like the
  onboarding intro. The title, the three benefits and the notice scroll and sit in the middle of
  the free space. An ink panel at the bottom does not scroll: two plan cards (height from their
  content), a lime button (`RemnaButtonVariant.Brand`), the price line and Restore purchase
  (`RemnaTextButtonTone.OnDark`). Peek peeks over the top edge of the panel.
- **Restore purchase** calls `Billing.restore()` (step 2). A Pro plan closes the paywall. A free plan shows "Remnas found no purchase for this account."
- A purchase closes the paywall and shows "You have Remnas Pro now."
- `FakeBilling.buy()` calls `PUT /dev/plan` and then loads the usage again. The server has that
  route only with `DEV_PLAN_SWITCH=true`.

The scan limit:

- `DefaultAnalysisFlowRepository` loads the usage again after each Analyze and each Switch kind
  that the server answered, also after a blocked one. It does not load it when no answer came.
- `SCAN_LIMIT_REACHED` on Preview: no error and no Retry. The screenshot stays on Preview, and
  `RemnaNavDisplay` shows `ScanLimitSheet` over it.
- `SCAN_LIMIT_REACHED` on a kind switch: the pending kind is cleared, the old draft opens again,
  and the same sheet shows. Its second sentence then says "Your draft did not change.", because
  the screenshot and its draft are still saved.
- The sheet has **See Remnas Pro** and **Not now**. A Pro user at the limit gets only **OK**.
- The sheet is at the root of `RemnaNavDisplay`, next to `IntakeDialogs`. One host serves both
  cases, and after a blocked switch the switch screen has already gone.
- `SessionViewModel` clears the usage when the session ends, like the library list.

Copy: the strings are under one comment in `res/values/strings.xml`. Only the texts of the approved
plan were seen by the user. Every other text there is new and needs review.

Known limits:

- Step 1 had no release variant. Step 2 compiled it for the first time.
- Two numbers are in the texts and not from the server: "30 scans every week" and "Save 50%".
  They are wrong when the Pro limit or a price changes.
- Step 1 was not driven on a device when it was built (2026-10-14).
- A refresh of the session that was sent before `PATCH /me` and answers after it can bring the
  old name back until the next refresh.

### Step 2: Google Play Billing and the release build

Built on 2026-10-14. The server part is in `../nestjs-backend` (`src/billing`).

| Question | Decision | Why |
|---|---|---|
| Play product | Subscription `remnas_pro`, base plans `monthly` and `yearly`, offer `trial-7d` on `yearly` | One product keeps upgrade rules simple |
| Library | `com.android.billingclient:billing-ktx` 9.1.0. Kotlin 2.2.10 reads its 2.3 metadata | Newest version |
| Where the code is | `PlayBilling`, `BillingGateway`, `GooglePlayBillingGateway`, `CurrentActivity` in `src/main` | Unit tests run `PlayBilling` with a fake gateway. Only `GooglePlayBillingGateway.kt` imports Google |
| Who checks a purchase | The server, with every token. It also acknowledges it | The app never makes a user Pro by itself |
| Link to the user | `obfuscatedAccountId` = `AuthUser.id` | The server refuses a token of another account |
| R8 | On since versionCode 10 (2026-11-20) | Play warned that the DEX code of 8.0 was not optimized (obfuscation 1%, fix by Feb 2027). Off before: fewer risks for the first test builds |

What changed:

- `Billing.restore()`: sends every token of `queryPurchasesAsync` to the server, then loads the
  usage. True when the account is Pro.
  - A token that the server refuses (4xx) does not stop the others.
  - A failure with no answer stops the restore.
  - When the account stays free, a pending payment or a purchase of another account is the
    failure, so the paywall can say why.
- `PlayBilling.buy()`: asks Google for the offers again, opens the Google sheet, sends the token,
  then loads the usage.
  - Yearly sells the offer with a free phase when Google returns it. Else the base plan offer.
  - A closed sheet is `DomainError.PurchaseCancelled`. The paywall shows no error.
  - A pending payment is `DomainError.PurchasePending`, also from `409 PURCHASE_PENDING`. The
    paywall stays open and shows "Google Play is still checking your payment. Remnas Pro starts
    when it is done."
  - `409 PURCHASE_OF_ANOTHER_ACCOUNT` shows "This purchase belongs to another Remnas account."
  - "Already owned" in Google runs `restore()`.
  - When the server answered "pro", the purchase is a success also if the usage does not load.
- Prices: the text of Google. The price per month of the yearly plan is the yearly price divided
  by 12, in the currency of Google. Free days come from a day or week period (`P7D`, `P1W`).
- `GooglePlayBillingGateway` connects at the first call and connects again when `isReady` is
  false. It holds no Activity: `CurrentActivity` keeps a weak reference, set in
  `MainActivity.onResume` and cleared in `onPause`. `launch` waits for `PurchasesUpdatedListener`.
- Purchase sync: `SessionViewModel` calls `Billing.restore()` once per signed-in user, with no
  message. A purchase that finished while the app was closed still reaches the server. In debug
  this is one more `GET me/usage`.
- `FakeBilling.restore()` (debug) only loads the usage again.

Build the release bundle:

1. Put the upload key in `android/keystore.properties` (gitignored) with `storeFile` (relative
   to `android/`), `storePassword`, `keyAlias` and `keyPassword`. Without the file the build is
   unsigned: good for a compile check, not for an upload.
2. In `android/local.properties` set `release.apiBaseUrl=https://staging.remnas.app/api/`. The
   build stops with a message when it is missing, not `https://`, or does not end with `/api/`.
3. Set `release.versionCode` (a whole number, higher for each upload, default 1) and
   `release.versionName` (default "1.0") in `local.properties`.
4. `./gradlew bundleRelease`. The file is `app/build/outputs/bundle/release/app-release.aab`.

The release build has no network security config, so Android allows only HTTPS.

Known limits of step 2:

- Nobody made a real purchase with this code. The connection, the Google sheet, pending
  payments and the real offer data were never tested with the real library.
- A purchase that finishes after the user left the paywall reaches the server only at the next
  session sync or Restore purchase.
- R8 is on since versionCode 10: `isMinifyEnabled` and `isShrinkResources`, rules in `app/proguard-rules.pro`. Each `bundleRelease` uploads its mapping file to Crashlytics. For a local test build, add `-x uploadCrashlyticsMappingFileRelease`.
- Google sign-in in a Play build needs the SHA-1 of the Play signing key in Google Cloud.

## Vietnamese

Added 2026-11-19. Target: young people in Vietnam. Same app (`com.dong.remnas`), same prices
(Google converts $4.99 / $29.99). The decisions came from an interview with the user.

| Question | Decision |
|---|---|
| Where the language is stored | `AppCompatDelegate.setApplicationLocales` with `autoStoreLocales` (`core/data/language/AppCompatLanguageRepository.kt`). Android 13+ also shows it in the system app settings. |
| Default | Follow the device: a `vi` device gets Vietnamese, every other device gets English. |
| Where the user changes it | A small button at the top left of the first intro page, and the "Language" row on Profile. Two options: English, Tiếng Việt. |
| What the backend gets | A `language` field (`en` / `vi`) in the analysis context, the term selection, `POST /auth/code` and `POST /auth/signup`. `locale` is unchanged. Old apps send nothing and get `en`. |
| AI output | Text the AI writes itself (task and reminder titles, an invented note title, definitions, the "nothing found" message) is in the app language. Text copied from the screenshot (names, addresses, event titles, note text, example sentences) stays as it is. |
| Part of speech | The value stays English (`noun`, `verb`, `adjective`, `adverb`) in every language: the word review has fixed chips with these values. The app shows a translated label (`core/ui/PartOfSpeechLabels.kt`). Changed on 2026-11-19, after the store screens showed no chip selected for "danh từ". |
| Dates and durations | Vietnamese writes the day before the month ("Th 7, 28 thg 11") and the date before the time ("27 thg 11, 2026 lúc 17:00"), in `CalendarLabels.kt`. Duration units come from `duration_unit_*` strings ("2 giờ 30 phút"). |
| Server error messages | The app maps the common error codes to its own strings (`core/ui/DomainErrorMessages.kt`). Rare codes still show the English server message. |
| Field errors | Validators return `FieldMessage` keys; the UI turns them into strings. Server field errors are shown as they arrive. |
| Onboarding samples | Vietnamese app: the event sample is a made-up Vietnamese chat (no real app name or logo). The word sample stays the English article; the definition comes back in Vietnamese. |
| Anki note type | Field names stay English: the note type lives in AnkiDroid, and a second one per language would split the user's cards. |
| Analytics | User property `app_language` (`en` / `vi`), set at each Activity start and on change. |
| Landing | `remnas.app/vi/` is a second Vite page; `/vi/privacy/` and `/vi/terms/` are translations, and the English pages are the official ones. |

Known limits:
- The same screenshot (same sha256) sent again after a language change returns the stored result in the old language.
- On Android 12 and older, check that dates follow the app language: `CalendarLabels.kt` uses `Locale.getDefault()`.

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
       Since 2026-10-13 the active tab also draws its label, see below.
     - The disc keeps `RemnaColors.Primary` and `RemnaShadows.Fab`. The reference the user picked
       (Linear Mobile) uses a white button there because it opens search; this one is the action
       the app exists for.
     - **A third tab, Profile, was added on 2026-10-11.** Profile is not in the Expo app; see the
       Auth section.
     - **The bar is glass, and it copies the behaviour and the style of Monee's bottom bar**
       (`MoneeBottomBar.kt`; the user asked for both on 2026-10-13). This replaces "icon-only"
       and the 56dp capsule above. The bar is still a pill with the tabs plus a separate round
       button, and the two still sit in the centre as one group.
       - The same as Monee:
         - Only the active tab shows its label, under its icon. The active tab is wider, it has
           a filled shape behind it, and its icon moves up. A tab change animates all of it,
           with Monee's springs and times.
         - The pill is 72dp tall with a 34dp corner. The button is a 62dp glass ring with a 50dp
           filled disc. `RemnaNavBarClearance` is 108dp again.
         - The glass: a 20dp blur of the screen behind (Haze 1.7.2, Monee's pin), a tint at
           45%, a sheen, inner lines and a 1dp white rim. One blur covers the pill and the
           button. Below API 31 there is no blur, and the tint is 72% so the icons stay clear.
       - Not the same as Monee:
         - The colours. Navy glass (`OnPrimarySoft`), white icons, and a blue active tab
           (`Primary`). The user picked this from four pictures of the real bar on 2026-10-13.
           The other three were a white active tab, and white glass with a blue or a light
           blue tab. Monee has olive glass and a yellow tab.
         - The width. Monee's pill fills the screen and its five tabs share the width. Here the
           pill is as wide as its three tabs: 48dp each, 96dp for the active one. The user
           picked this from two pictures: with three tabs a full-width pill makes the active
           tab very wide.
         - The active tab is 2 times as wide as the others. Monee has 2.2. With 2, three 48dp
           tabs and the button are 280dp, which fits a 320dp phone.
         - A larger system font makes the pill taller, by the height the label gains. A tab
           keeps its width, and a label that does not fit ends with "…".
       - **The tabs scroll horizontally when they do not fit** (the user's first request on
         2026-10-13). The pill then takes the width that is left beside the button, and the
         button never scrolls. With three tabs the bar always fits, so this starts only when a
         tab is added. The pill also scrolls by itself so the active tab shows in full.
       - **`RemnaNavDisplay` draws the bar, once, above the screens** (`TabNavBar`). Home,
         Library and Profile do not draw it any more.
         - Why: the tab animation needs one bar that stays on screen while the screen under it
           changes. A bar inside each screen is a new bar on every tab change.
         - Why also: the blur needs the screens as one source (`hazeSource` on `NavDisplay`),
           and Haze cannot blur a source that has the bar inside it.
         - The bar shows only while the screen on top is a tab (`NavKey.navTab()`), and it
           fades on the way to and from a screen with no bar.
         - A screen still leaves `RemnaNavBarClearance` free at its bottom.
       - Every tab has its label as `contentDescription`, as before. No label is in the
         semantics tree, so a test finds a tab with `onNodeWithContentDescription`.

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
sees the Sign in screen first and Home opens only when a session exists. The nav bar has a
third tab, **Profile**. **Sign out** and **Delete account** are on its **User settings** screen
since 2026-10-14: see "Remnas Pro".

Built:

- Screens from the approved mockup: Welcome (email first), Enter password, Create password, Enter
  code (signup / login / reset), This email uses Google, New password. Copy is in
  `res/values/strings.xml`.
- Welcome title and body (decided 2026-10-13). The title is "Sign in or sign up", not the mockup's
  "Sign in". The body is "Use your Google account or email. No account yet? We create one for you."
  - Why: there is no separate sign-up screen. A new email goes from Welcome to Create password.
    With the title "Sign in" a new user could not see where to create an account.
  - The hero is at most 36% of the screen height (`HERO_MAX_SCREEN_SHARE` in `AuthScaffold`).
    The longer body adds one line. On a 320 x 640dp screen the screen edge then cut the Continue
    button. A phone that is 800dp tall or more shows the same hero as before.
- `POST /auth/*` with `X-Remna-Device-Id` (a UUID created once in DataStore). Session handling:
  refresh token encrypted with an Android Keystore AES/GCM key, access token in memory, user kept
  so Home can show the email. Single-flight refresh. `401 UNAUTHENTICATED` refreshes once and
  retries once; `401 INVALID_REFRESH_TOKEN` deletes the tokens. Other refresh failures keep the
  token. Startup refreshes when a token is stored.
- Startup session-read failures show a retry screen (approved 2026-11-01). They keep the stored
  session and local draft, do not publish SignedOut, and do not start onboarding's reader of the
  same preferences file. Try again repeats the read; concurrent retries share one restore. A
  successful read opens the normal session gate and is not repeated. Cancellation stays cancellation.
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
  waits in the Activity and intake runs after sign-in. On a new install the onboarding intro shows
  before `AuthNavDisplay`: see "Onboarding".
- Toasts (2026-10-16). The signed-in app used to show a Material snackbar at the bottom. Those
  messages are now toasts at the top centre, below the status bar, in the same shape as the auth
  error toast: white text and icon, slide in from the top, 4 seconds, one at a time (a new
  message replaces the one on screen). The background and the icon change with the tone.
  Success is `#0F4C52` with a check: event saved, already saved, last event finished saving,
  name saved, feedback sent, Remnas Pro, "Account created.", "Signed out.", and "Your account
  was deleted." Info is `#7A5900` with an info icon: the seven "nothing of this kind" lines,
  a draft that timed out, and the two timed-out drafts that had added a calendar event. Those
  two event sentences are their own strings. The DomainError banners keep the older wording.
  Error is unchanged: red, with an alert icon, for a Google failure on an auth screen.
  "Account created." shows once over the signed-in app after an email sign-up, and after a
  Google sign-in whose response has `isNewUser`. Not after login, a password reset, or an
  existing Google user. "Signed out." shows once on Sign in after Sign out. A rejected refresh
  token does not show it. "Your account was deleted." shows once on Sign in after a successful
  delete. Each is an in-memory `AuthRepository.pendingNotice`, consumed when the toast is shown,
  so a rotation or a later visit does not show it again.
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
- Profile tab and Delete account (decided 2026-10-10 and 2026-10-11). Google Play requires
  account deletion inside the app.
  - `Profile` is a destination of `RemnaNavDisplay`, in `feature/profile`. It is the third tab of
    the nav bar (2026-10-11), so it shows the bar and has no back arrow. Like Library, it sits
    directly on Home: Back from it is Home, and the tabs never stack.
  - Home has no email row and no Sign out any more. The email is on the Profile tab, and Sign out
    is on User settings.
  - Sign out and Delete account moved from the Profile tab to the User settings screen on
    2026-10-14, with no change of behaviour. Every rule below still holds. Where a rule says "the
    Profile tab" or "a Profile screen" for these two actions, read "User settings".
  - Delete account asks first in one dialog. The dialog says what is deleted, that it cannot be
    undone, and that events already in the Android calendar stay (the contract does not delete
    them).
  - `AuthRepository.deleteAccount()` sends `DELETE /me` with the same 401 rule as `GET /me`. The
    request runs in the repository's own scope, so it does not stop when the user leaves the
    screen.
  - After a `204` the repository deletes the local session. The session gate then opens the
    Sign in screen, and `SessionViewModel` deletes the local data, the same as after Sign out.
  - After a `204` the Sign in screen shows "Your account was deleted." once, as a toast
    (2026-10-16). It does not stay until the next sign-in. See "Toasts" above.
    `AuthRepository.pendingNotice` holds it, in memory only, until the screen consumes it.
  - A failure keeps the session and shows one sentence. The user can tap Delete account again.
  - `AuthRepository.deletingAccount` is true while the request runs (2026-10-11). The request
    continues when the user leaves the Profile tab, so a Profile screen that opens during it
    reads this value: Sign out and Delete account stay disabled, and the sentence shows if the
    request fails. Only one request runs at a time.
  - A sign-in saves its session in the repository's own scope, and writes it to disk before it
    sets the user (2026-10-11). The Sign in screens leave as soon as the user is set, and that
    cancels the ViewModel that called. Before this, the first sign-in after an install did not
    reach the disk, because the Keystore is slow when it creates its key. The app looked signed
    in, but a restart signed the user out, and the next refresh found no session.
  - A refresh keeps its answer only when the session is still the one it was sent for
    (2026-10-11). Every change of the session is under one lock and raises a counter, and the
    refresh compares the counter before and after its request. Without this, a late answer saves
    a session again after Sign out or Delete account, or a rejected token of the last user signs
    the next user out.
  - The request, its second try and the local delete are only for the user who confirmed
    (2026-10-11). The session can change while the request is on the way: user A signs out and
    user B signs in. Without the check, the second try deletes B's account with B's token.
  - `AuthRepository.logOut()` runs in the repository's own scope too (2026-10-11). Sign out is on
    a tab now, and leaving the tab must not cancel it. It first waits for a refresh that is still
    running, so the server gets the newest refresh token to end.
  - Sign out deletes the local session first and tells the server after (2026-10-11). A slow
    network does not delay it, and nothing is deleted after the wait for the server.
  - The nav bar has one callback, `onTabClick(RemnaNavTab)`, and the active tab calls nothing.
    `RemnaNavDisplay.openTab()` is the one place that maps a tab to the back stack.
- Known limit: a delete that fails while the Profile tab is closed shows no sentence later. The
  user sees only that the account is still there.
- Known limit: the app shows "Your account was deleted." only after a `204`. When the first
  request deleted the account but its answer was lost, the second request is rejected and the
  user is signed out with no toast.

Still open:

- **Google client id setup.** Create the OAuth web client and the Android client (package + SHA-1)
  and put the web client id in `android/local.properties` as `remna.googleWebClientId`. Nothing in
  the repo hardcodes it.
- **Web page for account deletion requests.** Google Play requires it as well. It belongs in
  `landing/` and is not built.
- ~~**Onboarding.**~~ Answered on 2026-10-11: the intro shows before this flow, and the Sign in
  screen did not change. See "Onboarding".

