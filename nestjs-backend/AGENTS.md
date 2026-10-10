# Remnas NestJS backend

Independent NestJS service with its own PostgreSQL database. The Android app and any other client
build against this contract — do not invent endpoints, envelopes, or retention behavior here
without approval.

## Auth and environment

- Global prefix: `/api` (`app.setGlobalPrefix('api')`).
- Liveness and readiness routes are public.
- The calendar product API may be unauthenticated only behind
  `ENABLE_UNAUTHENTICATED_PRODUCT_API=true` (local development). No tokens, no auth headers on those
  routes. That flag cannot be true in production.
- Future hosted user-data routes require an approved authentication and authorization contract.
- Auth follows `docs/auth-contract.md`: `/api/auth/*` and `/api/me` (`src/auth/`), sessions in
  PostgreSQL, rate limits and email codes in Redis. Product data has no owner yet (rollout step 3).
  Read the contract before any change to auth, sessions, rate limits, or data ownership.

## Product API

| Endpoint                         | Notes                                                                                                                                                                                                         |
| -------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `POST /analyses`                 | multipart `screenshot` + `context` JSON string, header `Idempotency-Key`. Answers `outcome: "draft"` or `outcome: "existing_item"`; an unsupported screenshot is an error with code `UNSUPPORTED_SCREENSHOT`. |
| `POST /analyses/:id/reservation` | Calendar only                                                                                                                                                                                                 |
| `POST /analyses/:id/finalize`    | Calendar sends `androidCalendarId` + `androidEventId`; vocabulary sends the card                                                                                                                              |
| `POST /analyses/:id/selection`   | Vocabulary typed-word fallback only — tapping a listed candidate makes no request                                                                                                                             |
| `DELETE /analyses/:id`           | Reject / discard                                                                                                                                                                                              |
| `GET`, `DELETE /items[/:id]`     | Every kind in one list, newest first. A missing item is `ITEM_NOT_FOUND`.                                                                                                                                     |
| `GET /items/:id/screenshot`      | See below                                                                                                                                                                                                     |

Error envelope on non-2xx: `{ code, message, fieldErrors? }`. Map `code` to typed client errors.

**Screenshots are not plain URLs.** A fresh 32-byte access token is minted on **every single-item
read** and never on list reads; the client passes it back in the `x-remna-screenshot-token`
**header**, and the route sends `Cache-Control: private, no-store`. Cached screenshot URLs are stale
by design. List reads issue no token, so the library list cannot show thumbnails.

**One `Item` table holds confirmed items of every kind.** The fields of a kind are in
`Item.payload` (JSON). PostgreSQL does not check them, so each kind validates the payload with zod
on every write and every read. A new kind implements `KindHandler`
(`src/analysis/kind-handler.ts`) and adds one entry to the handler list in `ItemsModule`.

**`POST /analyses` can block ~125 s** (`MAX_ATTEMPTS=2 × ATTEMPT_TIMEOUT_MS=60_000`). Keep the
client call behind a repository seam: it is the single most likely thing to change (for example to
submit+poll or a split upload).

## Tooling

Strict TypeScript, ESLint, Prettier, Jest, Supertest, Prisma migrations, and separate
Docker-dependent integration tests (PostgreSQL + Redis). See `README.md` for run and quality commands.
