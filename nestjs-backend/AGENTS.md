# Remnas NestJS backend

Independent NestJS service with its own PostgreSQL database. The Android app and any other client
build against this contract — do not invent endpoints, envelopes, or retention behavior here
without approval.

## Auth and environment

- Global prefix: `/api` (`app.setGlobalPrefix('api')`).
- Liveness and readiness routes are public.
- Every product route (`/analyses`, `/items`) needs `Authorization: Bearer <access token>` and
  works only on the rows of that user. Without a valid token it answers `401 UNAUTHENTICATED`.
  There is no setting that opens these routes.
- A new product route gets `AccessTokenGuard`, and every query for it has `userId` in its `where`.
  A row of another user answers the same `404` as a missing row.
- Auth follows `docs/auth-contract.md`: `/api/auth/*` and `/api/me` (`src/auth/`), sessions in
  PostgreSQL, rate limits and email codes in Redis. Product data belongs to one user (rollout
  step 3, done).
  Read the contract before any change to auth, sessions, rate limits, or data ownership.

## Product API

| Endpoint                         | Notes                                                                                                                                                                                                                                                                                             |
| -------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `POST /analyses`                 | multipart `screenshot` + `context` JSON string, header `Idempotency-Key`. Answers `outcome: "draft"` or `outcome: "existing_item"`; an unsupported screenshot is an error with code `UNSUPPORTED_SCREENSHOT`. A draft answer has `alternativeKinds`: the other kinds the user can switch to.      |
| `POST /analyses/:id/reservation` | Calendar only                                                                                                                                                                                                                                                                                     |
| `POST /analyses/:id/finalize`    | Calendar sends `androidCalendarId` + `androidEventId`; vocabulary sends the card                                                                                                                                                                                                                  |
| `POST /analyses/:id/selection`   | Vocabulary typed-word fallback only — tapping a listed candidate makes no request                                                                                                                                                                                                                 |
| `POST /analyses/:id/kind`        | Body `{ kind, context }`. Moves the draft to another kind and answers the same draft envelope as `POST /analyses`. `KIND_NOT_FOUND` when the screenshot has nothing of that kind; the draft does not change. `KIND_SWITCH_IN_PROGRESS` (409) while another request runs the agent for this draft. |
| `DELETE /analyses/:id`           | Reject / discard                                                                                                                                                                                                                                                                                  |
| `GET`, `DELETE /items[/:id]`     | Every kind in one list, newest first. A missing item is `ITEM_NOT_FOUND`.                                                                                                                                                                                                                         |
| `GET /items/:id/screenshot`      | See below                                                                                                                                                                                                                                                                                         |
| `PUT /items/:id/anki-note`       | Vocabulary only. Body `{ noteId }`, answer `204`. Remembers the Anki note of a saved word in `Item.externalId`; the item answer returns it as `ankiNoteId`. A new `noteId` replaces the old one. `ANKI_NOTE_ALREADY_LINKED` (409) when another word of the user has that note.                    |

Error envelope on non-2xx: `{ code, message, fieldErrors? }`. Map `code` to typed client errors.

**Screenshots are not plain URLs.** A fresh 32-byte access token is minted on **every single-item
read** and never on list reads; the client passes it back in the `x-remna-screenshot-token`
**header**, and the route sends `Cache-Control: private, no-store`. Cached screenshot URLs are stale
by design. List reads issue no token, so the library list cannot show thumbnails.

**One `Item` table holds confirmed items of every kind.** The fields of a kind are in
`Item.payload` (JSON). PostgreSQL does not check them, so each kind validates the payload with zod
on every write and every read. A new kind implements `KindHandler`
(`src/analysis/kind-handler.ts`) and adds one entry to the handler list in `ItemsModule`.
`Item.externalId` is the id of the item in the other app: the Android event id of an event, set at
finalize, and the Anki note id of a word, set later by the app, or null.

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
place of an event; the word, its definition and its sentence). It calls the real model, at most 10
times per minute, and is not part of `yarn verify`.

**The model is a setting.** `GOOGLE_AI_MODEL` names the Gemini model (default
`gemini-3.5-flash-lite`), and `Analysis.model` stores the id that answered each analysis. Run
`yarn eval:kinds` after a change of model or of the extraction prompt: it prints the model, the
scores, and the text of every draft.

**`POST /analyses` can block ~125 s** (`MAX_ATTEMPTS=2 × ATTEMPT_TIMEOUT_MS=60_000`). Keep the
client call behind a repository seam: it is the single most likely thing to change (for example to
submit+poll or a split upload). `POST /analyses/:id/kind` can block for the same time when it
runs the agent.

## Tooling

Strict TypeScript, ESLint, Prettier, Jest, Supertest, Prisma migrations, and separate
Docker-dependent integration tests (PostgreSQL + Redis). See `README.md` for run and quality commands.
