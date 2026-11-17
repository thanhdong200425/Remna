# Remnas NestJS backend

Independent NestJS service with its own PostgreSQL database. The Android app and any other client
build against this contract — do not invent endpoints, envelopes, or retention behavior here
without approval.

## Auth and environment

- Global prefix: `/api` (`app.setGlobalPrefix('api')`).
- Liveness and readiness routes are public.
- Every product route (`/analyses`, `/items`, `/me/usage`, `/feedback`, `/billing`) needs
  `Authorization: Bearer <access token>` and works only on the rows of that user. Without a valid token it answers `401 UNAUTHENTICATED`.
  There is no setting that opens these routes.
- A new product route gets `AccessTokenGuard`, and every query for it has `userId` in its `where`.
  A row of another user answers the same `404` as a missing row.
- Auth follows `docs/auth-contract.md`: `/api/auth/*` and `/api/me` (`src/auth/`), sessions in
  PostgreSQL, rate limits and email codes in Redis. Product data belongs to one user (rollout
  step 3, done).
  Read the contract before any change to auth, sessions, rate limits, or data ownership.

## Product API

| Endpoint                         | Notes                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                |
| -------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `POST /analyses`                 | multipart `screenshot` + `context` JSON string, header `Idempotency-Key`. Answers `outcome: "draft"` or `outcome: "existing_item"`; a screenshot with no text worth keeping is an error with code `UNSUPPORTED_SCREENSHOT`, and one the agent cannot read is `UNREADABLE_SCREENSHOT`. A draft answer has `alternativeKinds`: the other kinds the user can switch to.                                                                                                                                                                                                                 |
| `POST /analyses/:id/reservation` | Calendar only                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                        |
| `POST /analyses/:id/finalize`    | Calendar sends `androidCalendarId` + `androidEventId`; vocabulary sends the card; a place sends `{ name, address, note }`; a contact sends `{ name, company, jobTitle, phones, emails }`; a task sends `{ title, dueDate, dueTime, note }`; a reminder sends `{ title, date, time, note }`; a note sends `{ title, text, links }`. Every key is needed, also one with `null` or an empty list. A body that is not valid answers `422` with `INVALID_PLACE_DRAFT`, `INVALID_CONTACT_DRAFT`, `INVALID_TASK_DRAFT`, `INVALID_REMINDER_DRAFT` or `INVALID_NOTE_DRAFT` and `fieldErrors`. |
| `POST /analyses/:id/selection`   | Vocabulary typed-word fallback only — tapping a listed candidate makes no request                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                    |
| `POST /analyses/:id/kind`        | Body `{ kind, context }`. Moves the draft to another kind and answers the same draft envelope as `POST /analyses`. `KIND_NOT_FOUND` when the screenshot has nothing of that kind; the draft does not change. `KIND_SWITCH_IN_PROGRESS` (409) while another request runs the agent for this draft.                                                                                                                                                                                                                                                                                    |
| `DELETE /analyses/:id`           | Reject / discard                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                     |
| `GET`, `DELETE /items[/:id]`     | Every kind in one list, newest first. A missing item is `ITEM_NOT_FOUND`.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                            |
| `GET /items/:id/screenshot`      | See below                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                            |
| `PUT /items/:id/anki-note`       | Vocabulary only. Body `{ noteId }`, answer `204`. Remembers the Anki note of a saved word in `Item.externalId`; the item answer returns it as `ankiNoteId`. A new `noteId` replaces the old one. `ANKI_NOTE_ALREADY_LINKED` (409) when another word of the user has that note.                                                                                                                                                                                                                                                                                                       |
| `PUT /items/:id/calendar-event`  | Task and reminder only. Body `{ eventId }`, answer `204`. Remembers the Android calendar event of a saved task or reminder in `Item.externalId`; the item answer returns it as `calendarEventId`. A new `eventId` replaces the old one. `CALENDAR_LINK_NOT_SUPPORTED` (409) for another kind, `CALENDAR_EVENT_ALREADY_LINKED` (409) when another item has that event.                                                                                                                                                                                                                |

Error envelope on non-2xx: `{ code, message, fieldErrors? }`. Map `code` to typed client errors.

## Plan, scan limit and feedback

| Endpoint                         | Notes                                                                                                                                                                                                                                                                                      |
| -------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `GET /me/usage`                  | Answers `{ plan: "free" \| "pro", used, limit, resetsAt }`. `resetsAt` is the next Monday 00:00 UTC.                                                                                                                                                                                       |
| `PATCH /me`                      | Body `{ displayName }`: 1 to 50 characters, or `null` to remove it. Answers the user. `INVALID_DISPLAY_NAME` (400) with `fieldErrors.displayName`. See `docs/auth-contract.md`.                                                                                                            |
| `POST /feedback`                 | Body `{ message, category?, appVersion?, osVersion? }`, answer `204`. `category`: `"bug"`, `"enhancement"`, or `"other"` (default for older clients). The message has 1 to 2,000 characters. `INVALID_FEEDBACK` (400) with `fieldErrors`; `RATE_LIMITED` (429) after 5 in 24 hours.        |
| `POST /billing/google/purchases` | Body `{ purchaseToken }`, answer `200 { plan }`. Reads the purchase from Google, stores it, acknowledges it, and sets `User.plan`. The same token can be sent again. `INVALID_PURCHASE` (400), `PURCHASE_OF_ANOTHER_ACCOUNT` (409), `PURCHASE_PENDING` (409), `BILLING_UNAVAILABLE` (503). |
| `PUT /dev/plan`                  | Body `{ plan: "free" \| "pro" }`, answer `204`. Works only with `DEV_PLAN_SWITCH=true`, else `404`. Production refuses to start with that value.                                                                                                                                           |

**A user has a number of scans per week** (`src/usage/`). A scan is a new screenshot with a result,
or a kind switch with a result. `SCAN_LIMIT_FREE_PER_WEEK` (default 3) and `SCAN_LIMIT_PRO_PER_WEEK`
(default 30) set the number for `User.plan`. The week starts on Monday 00:00 UTC. `POST /analyses`
and `POST /analyses/:id/kind` answer `429 SCAN_LIMIT_REACHED` when no scan is left: before the file
is written and before the agent runs.

- The scan is taken before the agent call, in one SQL statement on `ScanUsage`, so two requests at
  the same moment cannot both take the last scan. It is given back when there is no result
  (`UNSUPPORTED_SCREENSHOT`, `UNREADABLE_SCREENSHOT`, `KIND_NOT_FOUND`, `DRAFT_CHANGED`, a failed
  agent call).
- `ScanUsage.aiCalls` counts every agent call for a scan, also one with no result. Its limit is 3
  times the scan limit. It is given back only when the agent did not answer. `GET /me/usage` answers
  `used = limit` when it is reached.
- A repeated request (the same `Idempotency-Key` or the same image), a switch to a kind with a
  stored draft, and `POST /analyses/:id/selection` cost no scan.
- The app sends `"sample": true` in `context` for an onboarding sample. The first 2 sample scans of
  an account are free (`User.sampleScansUsed`, `SAMPLE_SCAN_LIMIT`), and `Analysis.sample` makes a
  kind switch on them free too. A third one counts like every other scan. The server cannot check
  that the picture is a sample: the app draws it, with the date of the day.
- Sample AI processing has a separate limit of 3 responses per account per week
  (`ScanUsage.sampleAiCalls`, `SAMPLE_AI_CALL_LIMIT_PER_WEEK`), resetting Monday 00:00 UTC.
  It covers new sample uploads and AI-backed switches on sample drafts. No-result responses keep
  the AI count but return the free successful-sample slot; server errors return both. Cached results
  use no AI budget. At the limit, these routes answer `429 SAMPLE_LIMIT_REACHED`; normal screenshot
  scans and their weekly usage are independent of this limit.
- Typed-word lookups have a separate weekly budget of 3 AI responses for Free and 30 for Pro
  (`ScanUsage.wordLookupCalls`), also resetting Monday 00:00 UTC. It applies across all drafts,
  including samples, and never consumes scans or successful free samples. A response with no
  definition still counts; system errors refund the original week's reservation.
- AI-backed word lookups additionally allow 5 attempts per account in a 60-second Redis window.
  System errors do not refund this minute limit. Cached candidates bypass both limits. Concurrent
  requests for the same word and draft version share in-flight work within one API process (the
  deployment runs one process); PostgreSQL and Redis enforce both limits across processes.
  Weekly exhaustion answers `429 WORD_LOOKUP_LIMIT_REACHED`; minute exhaustion answers
  `429 RATE_LIMITED` with `Retry-After`. Redis failure answers `503 ANALYSIS_UNAVAILABLE` before AI.
- `User.plan` is PRO while the user has a `PlaySubscription` row that is paid: `ACTIVE`,
  `IN_GRACE_PERIOD`, or `CANCELED` with an end time in the future. `PUT /dev/plan` is for local
  development only.
- A feedback message is private text of the user: the log has the user id only. Nothing reads the
  `Feedback` table yet; use Prisma Studio or SQL.

**Google Play is the source of a paid plan** (`src/billing/`). The server never trusts the app about
a purchase. It reads the purchase from the Google Play Developer API by its token
(`PlayDeveloperApi`, faked in every test), stores a copy in `PlaySubscription`, and sets
`User.plan` from the copies.

- The app sets `obfuscatedAccountId` to the user id. A token of another account answers `409`.
- The server acknowledges a purchase after it stored it. Google refunds a purchase that nobody
  acknowledged within 3 days.
- A new token with `linkedPurchaseToken` (a plan change or a new start) expires the old row.
- `PlayNotificationsService` pulls Google notifications from Pub/Sub
  (`GOOGLE_PLAY_PUBSUB_SUBSCRIPTION`) and reads the purchase again. It ignores the kind of the
  notification, so a repeated or late message is safe. A failed read sends the message back
  (`nack`).
- `PlayRecheckService` reads again, every hour, each row past its end time that is not `EXPIRED`.
  It covers a notification that never arrived.
- Never log a purchase token. Log the user id and the state.
- Setup in Play Console and Google Cloud: `docs/play-billing-setup.md`. Staging server:
  `docs/staging-runbook.md`, files in `deploy/`.

**Email codes go through `EMAIL_TRANSPORT`.** `console` prints them (local only; production
refuses it). `resend` sends them with one `fetch` (`ResendEmailSender`), and needs `RESEND_API_KEY`
and `EMAIL_FROM`. The email has an HTML part and a plain-text part, both from `codeEmailContent()`
(`src/auth/code-email.ts`). Its two images are PNG files of the landing page (`landing/public/email/`,
made by `yarn brand:images` in `landing/`), so they show only after that change is deployed to
`remnas.app`.

**Behind a proxy, set `TRUST_PROXY`** (`loopback` behind Caddy on the same server). Without it,
`req.ip` is the IP of the proxy, and the IP rate limits of auth block every user together.

**The agent logs the token counts of every model call** (`aiUsage`, `inputTokens`, `outputTokens`),
to measure the cost of a scan. Numbers only.

**Screenshots are not plain URLs.** A fresh 32-byte access token is minted on **every single-item
read** and never on list reads; the client passes it back in the `x-remna-screenshot-token`
**header**, and the route sends `Cache-Control: private, no-store`. Cached screenshot URLs are stale
by design. List reads issue no token, so the library list cannot show thumbnails.

**One `Item` table holds confirmed items of every kind.** The fields of a kind are in
`Item.payload` (JSON). PostgreSQL does not check them, so each kind validates the payload with zod
on every write and every read. `Item.externalId` is the id of the item in the other app: the
Android event id of an event, set at finalize, the Anki note id of a word and the Android event id
of a task or a reminder, both set later by the app, or null. A place, a contact and a note have
none: Maps and a notes app have no id, and the Contacts form of the phone gives none back.

**Seven kinds exist: `calendar`, `vocabulary`, `place`, `contact`, `task`, `reminder`, `note`.** A
new kind needs all of this:

- its name in `WIRE_KINDS` (`src/analysis/analysis.schemas.ts`) and in the `AnalysisKind` enum, with
  a migration that only adds the enum value;
- its fields in the flat agent output (`agentExtractionSchema`), under a name no other kind uses;
- its rules in the extraction prompt and its label in `KIND_LABEL`
  (`src/analysis/analysis-agent.service.ts`);
- a module with a `KindHandler` (`src/analysis/kind-handler.ts`), and one entry in the handler list
  in `ItemsModule`;
- cases in the test set (`test/eval/kind-cases.ts`).

**A place and a contact draft hold candidates.** The draft is `{ candidates: [...] }`: 1 to 5
places or contacts, the main one first. The app shows the first one, and the user can choose
another and change every field. So `finalize` stores the values of the request and does not read
the draft. A place needs a name or an address. A contact needs a name and at least one phone or
email, with at most 3 of each. A phone needs 3 digits; an email needs one `@` with text on both
sides and no space (`isPhone`, `isEmail` in `src/contact/contact.schemas.ts`; the Android app has
the same two rules).

**A task and a reminder draft hold candidates too**, and the time zone of the phone:
`{ candidates: [...], timeZone }`. Dates and times are wall-clock values in that zone, and the item
stores the zone. A task needs a title; a due time needs a due date. A reminder needs a title, a date
and a time; a time that has passed is allowed. A reminder draft can miss the date or the time, so
the user adds them before `finalize`.

**A note draft is one note, with no candidates:** `{ title, text, links }`. The agent copies the
text of the screenshot and writes only the title. Its fields in the agent output are `noteTitle`,
`noteText` and `noteLinks`, with wider limits than a note has: `NoteDraftService` cuts the text at
4,000 characters and the title at 200, so a long screenshot still gives a draft. A note needs a text
or a link, and the title can be null. A link is `http://`, `https://` or no scheme, then a host with
a dot, with no space and no `user@host` form (`isLink` in `src/note/note.schemas.ts`; the Android
app has the same rule). The app opens a saved link in the browser, so no other scheme may pass. A
link with no scheme is stored with `https://`. A bad link of the agent is dropped; a bad link of the
user answers `422` with the key of its row, for example `links.1`. At most 5 links.

**The agent picks one kind and lists the others.** A date for something to attend is a calendar
event. A business card, a profile or a signature is a contact. `alternativeKinds` has `place` only
when the screenshot gives a street address or names a venue that a map can find (a cafe, a concert
hall; not a room or a floor), and `contact` only when it gives a phone number or an email address.
Something to do at an exact time, or "remind me", is a reminder; something to do with only a
deadline date or no date is a task. `task` is an alternative only for a clear to-do item or a
deadline, and `reminder` only for a date and a time of something to do, never for an event.

**A note is the last choice.** The agent picks `note` only when none of the six other kinds fits and
the screenshot has text worth keeping: a recipe, a list, a quote, code, a link, a receipt. So every
screenshot that gave a kind before step 5 still gives that kind. `note` is never in
`alternativeKinds`, because almost every screenshot has text; the app offers it in its list of other
kinds, and `POST /analyses/:id/kind` then makes a note from every screenshot with text. The answer
is `unsupported` only for a screenshot with no text worth keeping (a photo, a game, a screen with
only the controls of an app), or one the agent cannot read. A text that names a venue and says
something about it is a place and not a note.

**The prompt of a switch says the asked kind first and last** (`forcedKindPrompt`). With seven kinds
the prompt is long, and with the request only in its last lines a switch to a place answered
`calendar` in 4 of 13 cases of the test set. For a switch to `note` it also says that every
screenshot with readable text holds a note (`FORCED_KIND_MEANING`): without that line the agent
read "this is an event" as "this holds no note".

**The agent logs fixed error categories, provider and HTTP status only.** Never log
provider error messages or raw output: they can hold screenshot text, prompts or keys.

**A draft can switch to another kind.** `Analysis.kind` is the kind of `Analysis.draft`, and
`POST /analyses/:id/kind` can change it. The agent runs at most once per kind for one screenshot:
`Analysis.otherDrafts` keeps the draft of each kind the user left, and `null` for a kind with no
result. This also holds for requests at the same moment: a request takes
`Analysis.switchLockedUntil` with one conditional update before it calls the agent, and then reads
the draft again. A second request in that time answers `409 KIND_SWITCH_IN_PROGRESS`. A request for
the kind the draft is on already changes nothing and answers the draft, so a client can send it
again after a lost answer or after that 409. `Analysis.detectedKinds` is every kind the agent saw
in the first analysis, its own choice first. `yarn eval:kinds` measures the agent on synthetic
screenshots (`test/eval/`): the kinds it finds, and the drafts it makes (title, date, times and
place of an event; the word, its definition and its sentence; the name and address of a place; the
name, phones, emails and company of a contact; the title and due date and time of a task; the
title, date and time of a reminder; the title, the copied text and the links of a note). It calls
the real model about 125 times, at most 10 times per minute, takes about 13 minutes, and is not part
of `yarn verify`.

**One model call answers at most 4,096 output tokens** (`maxOutputTokens` in
`analysis-agent.service.ts`). A note is the kind that needs them: the prompt asks for about 3,000
characters of copied text at most.

**AI providers are settings.** Claude is the main provider in production; Gemini is the fallback.

- `AI_PROVIDER=claude|gemini` selects the primary. The code default stays `gemini`, so an old
  `.env` without this line keeps working.
- `CLAUDE_API_KEY` / `CLAUDE_AI_MODEL` (default `claude-haiku-5-5`) and `GOOGLE_API_KEY` /
  `GOOGLE_AI_MODEL` (default `gemini-3.5-flash-lite`) configure each provider.
- `AI_FALLBACK_ENABLED=true` lets the next attempt use the other configured provider on
  credit/quota errors, 429, 5xx, network errors, timeouts and Claude refusals. Other errors do not
  switch. Invalid output is tried again on the same provider.
- The budget is two attempts of 60 s in total, also with a fallback. A second try on the same
  provider after a provider error waits `SAME_PROVIDER_RETRY_DELAY_MS` (1.5 s) first. Scan and
  lookup reservations cover the whole operation.
- `AnalysisAgentResult.model` is the model that answered this request, and `AnalysisService`
  stores it in `Analysis.model`. Never change model state on the singleton.
- Claude gets the schema as one forced tool call with thinking off. Native JSON schema output
  answers 400 above 16 nullable or union fields, and the extraction schema has 32.
- Claude's tool input is not limited to the schema while the model writes it. `invokeClaude`
  validates the raw tool input with Zod, after `dropUnknownReviewFields`: Claude sometimes puts
  field names of other kinds into `needsReviewFields`, which holds calendar fields only.
- All outputs pass the same Zod schema and kind validation before persistence. Claude resizes only
  its outbound image copy when a provider limit needs it; the stored original does not change.
- Only fixed metadata and token counts are logged. Gemini needs paid billing for real screenshots,
  also as the fallback. The privacy page (`landing/public/privacy/`) names both providers.
- At start, `LangChainAnalysisAgent.onApplicationBootstrap` logs one line such as
  `AI provider: claude (claude-haiku-5-5), fallback: gemini (gemini-3.5-flash-lite)`. A primary
  with no key is a warning. Names and models only, never a key.
- Setup and the full rules: `README.md`, "AI provider and fallback". Run `yarn eval:kinds` after a
  model or prompt change, with `AI_FALLBACK_ENABLED=false` to measure one provider alone. It uses
  synthetic screenshots and makes paid calls.

**`POST /analyses` can block ~125 s** (`MAX_AGENT_MS`: `MAX_ATTEMPTS=2 × ATTEMPT_TIMEOUT_MS=60_000`
plus `SAME_PROVIDER_RETRY_DELAY_MS=1_500`). Keep the
client call behind a repository seam: it is the single most likely thing to change (for example to
submit+poll or a split upload). `POST /analyses/:id/kind` can block for the same time when it
runs the agent.

## Tooling

Strict TypeScript, ESLint, Prettier, Jest, Supertest, Prisma migrations, and separate
Docker-dependent integration tests (PostgreSQL + Redis). See `README.md` for run and quality commands.
