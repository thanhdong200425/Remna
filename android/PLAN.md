# Remna Android migration plan

Rewrite of `../expo/` as a native Kotlin / Jetpack Compose app against the same backend. Conventions,
decisions and working agreement live in `CLAUDE.md`; this file is the build order.

**Not in scope:** authentication, analytics, crash reporting, CI, backend deployment, iOS, Play
release infrastructure, dark mode, offline support. Landing-page extraction and deleting `../expo/`
happen after parity, as separate jobs.

## Milestones

Each milestone closes only when `./gradlew assembleDebug testDebugUnitTest spotlessCheck` passes
**and** the flow has been driven on a device against the running backend, with what was not covered
reported.

| # | Milestone | Exit criteria |
|---|---|---|
| **M0** | Foundation | App launches to an empty Home. Gradle + Hilt + Nav3 + Retrofit + DataStore + theme + design system in place; LAN-IP base URL resolving. |
| ~~**M1**~~ | ~~Intake and analyze~~ | **Done 2026-09-09.** Share Sheet and photo picker both reach Preview; Analyze uploads and routes to draft / existing item / nothing-found. Device-verified on a Pixel 10 Pro against the running NestJS backend. |
| **M2** | Calendar draft → event | Draft card with validation and pickers; calendar permission; reserve → create → finalize, crash-safe. Device-verified: event in Google Calendar, item in Remna. |
| **M3** | Library | Home, library list with search/filter/grouping, both detail screens, screenshot rendering, delete. Device-verified delete round trip including the Android event. |
| **M4** | Vocabulary | Word choice with inline highlighting, typed-word fallback, card review, finalize, detail screen. Device-verified. |

M0–M3 is the shipped Calendar flow. M4 is the flow still in progress in Expo — expect `../expo/` to
be an incomplete reference there and ask rather than infer.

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
| `app/calendar-item/[id].tsx` | `CalendarItemDetail(id)` | library | |
| `app/vocabulary-item/[id].tsx` | `VocabularyItemDetail(id)` | library | |
| `app/handle-share.tsx` | — | — | **No destination.** Intent handling in `MainActivity` resolves straight to `Preview`; `+native-intent.ts` and the redirect screen disappear. |
| `app/index.web.tsx` | — | — | Landing page; leaves with `../expo/`. |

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

**Dates:** the Expo code carries wall-clock strings and converts through `Date` purely as a
component carrier, with a long comment explaining why it must never cross zones. On minSdk 26,
`LocalDate`/`LocalTime` express that directly, so the hazard disappears rather than being ported.
Serialize back to the same `YYYY-MM-DD` / `HH:mm` strings the API requires — the regexes in
`calendar.schemas.ts` are the contract.

## API mapping

Base URL ends `/api`. One `RemnaApi` Retrofit interface, one file.

| Call | Retrofit |
|---|---|
| Analyze | `@Multipart POST("analyses")` — `@Part screenshot`, `@Part("context")` JSON string, `@Header("Idempotency-Key")` |
| Reserve | `POST("analyses/{id}/reservation")` → `ReservationResponse(analysisId, kind, status, draft, startAt, endAt)` |
| Finalize (calendar) | `POST("analyses/{id}/finalize")` with `{androidCalendarId, androidEventId}` |
| Finalize (vocabulary) | same path, body is the reviewed card |
| Typed term | `POST("analyses/{id}/selection")` with `{term}` → draft with `selectedTerm` set |
| Cancel | `DELETE("analyses/{id}")` — treat 404 as success |
| Items | `GET`/`DELETE` on `calendar-items[/{id}]` and `vocabulary-items[/{id}]` |

`context` is `{now, timeZone, locale}` — ISO-8601 with offset, IANA zone, BCP-47 locale.

**Two client-level details that will bite if missed.** OkHttp's default read timeout is 10 s and
analyze can block ~125 s, so analyze needs its own derived client with a raised read timeout — do
not raise it globally. And the analyze call goes behind a repository seam, because the Workers
migration may turn it into submit+poll or a split upload (`CLAUDE.md` → Backend).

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

**Reject** — delete the pending Android event if any → cancel the draft → delete the cached file →
reset.

**Restore on launch** — read the flow from DataStore and resume: no analysis → `Preview`; calendar
analysis → `Draft`; vocabulary analysis with a selection → `Draft`; without one → `ChooseWord`.

## Pure logic to port

Each of these is Kotlin-in, Kotlin-out with a JUnit suite ported from its Jest counterpart.

| From `expo/src/lib/` | To | Note |
|---|---|---|
| `calendar-datetime.ts` | `core/common/CalendarDateTime.kt` | Duration, labels, minute shifting. Re-expressed on `java.time`. |
| `calendar-draft-validation.ts` | `core/common/CalendarDraftValidation.kt` | Field errors keyed by `CalendarField` |
| `vocabulary-card-validation.ts` | `core/common/VocabularyCardValidation.kt` | `term` + `definition` required |
| `candidate-highlighting.ts` | `core/common/SentenceSegmentation.kt` | **Port the offsets map, don't simplify it.** Kotlin's `lowercase()` is not length-preserving either (Turkish `İ` → `i` + combining dot), so a lowered index cannot slice the original. |
| `library-grouping.ts` | `core/common/LibraryGrouping.kt` | Search text, filter, two-bucket grouping, counts |
| `saved-item-display.ts` | `feature/library` | Title/subtitle/route per item kind |
| `saved-items.ts` | `feature/library` | Merge both kinds, newest first |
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
| Screenshots | Coil fetcher attaching `x-remna-screenshot-token`, disk cache off. Token arrives with each single-item read and rotates. |

## Design system port

`expo/src/constants/theme.ts` → `core/designsystem/theme/RemnaColors.kt`, `RemnaTheme.kt`,
`RemnaType.kt`. Exact hex values; radii 14/22/28/999; control heights 52/46/44/38; four shadow
presets. Light only, dynamic color off.

Primitives from `expo/src/components/ui/`: `Button`, `IconButton`, `Card`, `Chip`, `FormField`,
`DateTimeField`, `DetailRow`, `ListRow`, `ScreenHeader`, `SectionLabel`, `TypeBadge`, `EmptyState`,
`Icon`, plus `FloatingNavBar`. Each gets a `@Preview`. Shadows are the known trap — Compose
`shadow()` renders differently from RN `boxShadow`; match visually against the running Expo app
rather than by translating numbers.

## Risks and open questions

**Blocking nothing yet, but needs answers before the milestone that hits it:**

1. **Calendar permission denied** (M2) — the Expo app throws `"Calendar permission is required."` and
   that is all. What should the user see, and can they still save the Remna item without an event?
   That question is currently unanswerable from `PLAN.md`.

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
4. ~~**`POST /analyses` on Workers**~~ — deferred by the user: build against the live NestJS contract
   and revisit only once Compose reaches parity. The analyze call still sits behind
   `AnalysisFlowRepository`, so a submit-and-poll rewrite stays a data-layer change.

**Known and accepted:** no thumbnails in the library list (list reads issue no screenshot token);
vocabulary is an incomplete reference in Expo; the ~125 s analyze wait is a real user-facing wait
with no progress signal beyond a spinner, exactly as today.
