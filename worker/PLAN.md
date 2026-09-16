# Remna backend migration: NestJS → Cloudflare Workers

**Status:** Phase 1 complete (measurements only, outside the repo). No Worker code exists in the
repository yet. Phases 2–9 outstanding.

This plan covers replacing `nestjs-backend/` with a Cloudflare Worker. It changes no product
behaviour: the API contract, error codes, and screenshot access model are preserved verbatim.
Product scope stays defined by the root `PLAN.md`.

## Why

The user's stated motivations were zero operations cost and edge latency.

The first holds operationally: no container to run, no cold starts, no region to choose, scale to
zero. D1 and R2 land inside the free tier at this volume. It holds less well on price than it first
looked — phase 1 established that the 10 ms CPU ceiling on the Workers Free plan cannot cover this
design, so any eventual hosting starts at Workers Paid. Nothing is hosted today, so this is a future
cost rather than a current one.

The second largely does not, and the plan does not pretend otherwise. D1 lives in a single region,
so a Worker far from the database pays the same round-trip Postgres would, and `POST /analyses` is
dominated by a Gemini call with a 60-second timeout. The real wins are operational, plus edge
caching for screenshot reads if that is ever wanted.

## Decisions

| Area | Decision | Replaces |
| --- | --- | --- |
| Database | Cloudflare D1 (SQLite) | PostgreSQL |
| Data layer | Drizzle | Prisma |
| Migrations | `wrangler d1 migrations apply` | `prisma migrate` |
| Object storage | R2 | Repository-local runtime folder |
| Screenshot serving | Same authenticated route, R2 behind it | Same route, filesystem behind it |
| Image validation | Hand-rolled PNG/JPEG/WebP header parser | `sharp` (native libvips) |
| AI calls | Keep LangChain — measured, fits in 5% of the limit | Nothing; agent ports as-is |
| HTTP layer | Hono | NestJS controllers, modules, DI |
| API docs | `@hono/zod-openapi` | `@nestjs/swagger` |
| Tests | Vitest + `@cloudflare/vitest-pool-workers` | Jest + Supertest + Docker Postgres |
| Retention | Cron Trigger, hourly | `setInterval` in `AnalysisCleanupService` |
| Finalize idempotency | Insert, catch unique-constraint conflict | Interactive transaction |
| Deployment | `wrangler dev` only, local | `nest start` |
| Migration style | Build alongside, cut over once at parity | — |

### Alternatives considered and rejected

- **Postgres + Hyperdrive.** Would have kept `schema.prisma` and the repository layer untouched, at
  roughly $5/month plus an external database vendor and continued Docker use in tests. Rejected on
  cost and operational surface; nothing in the schema genuinely needs Postgres.
- **Prisma on D1.** Keeps the schema as source of truth but is heavy in a Worker bundle, and the
  transactions need restructuring either way.
- **R2 presigned URLs.** Cheaper at scale and keeps bytes out of the Worker, but requires R2 S3-API
  credentials as secrets and would replace the rotate-token-on-read model with URL expiry. Rejected
  to keep the client contract identical.
- **Rewriting the agent to direct Gemini REST unconditionally.** Originally chosen, then reversed.
  LangChain does run on Cloudflare Workers; the only objection was bundle weight against the script
  size limit, which is a measurement rather than an opinion. Rewriting the AI client at the same time
  as the runtime, database, ORM, storage layer, and image validator would make the parity check
  ambiguous. Phase 1 then settled it on evidence: LangChain fits in 5% of the size limit, and the
  REST client turned out to be only ~2.3 KiB smaller once zod is counted on both sides.
- **Cloudflare Images binding for validation.** Real decoding and free resizing, but a billed
  product and another binding. Revisit only if server-side resizing before the Gemini call is
  wanted.

## What has to change, and where

### 1. `sharp` — one production call site

`nestjs-backend/src/analysis/image-validator.service.ts:48` calls
`sharp(buffer, { failOn: 'error' }).metadata()`. Three fields are consumed:

| Field | Used at | Error code preserved |
| --- | --- | --- |
| `format` → MIME, compared to the client's claimed type | `:57-68` | `SCREENSHOT_TYPE_MISMATCH` |
| `width` / `height` present | `:69-75` | `INVALID_SCREENSHOT_DIMENSIONS` |
| `width × height` ≤ 25 MP | `:76-82` | `SCREENSHOT_TOO_MANY_PIXELS` |
| decode failure | `:49-55` | `INVALID_SCREENSHOT` |

`MAX_BYTES` (`:38`) is `buffer.length` and the sha256 (`:90`) is `node:crypto`; neither needs sharp.
sharp is a native libvips binary and cannot run in a V8 isolate.

Replacement: a pure function `(bytes: Uint8Array) => { format, width, height }` reading the PNG IHDR
chunk, JPEG SOF markers, and WebP VP8/VP8L/VP8X headers. No dependency, runs identically in Node and
workerd. It does not decode pixel data, so a file with a valid header and a corrupt body reaches
Gemini rather than being rejected upfront; Gemini rejects it and the existing retry path surfaces
the same failure.

`node:crypto`'s `createHash` becomes `crypto.subtle.digest('SHA-256', ...)`.

**Test fixtures:** `image-validator.service.spec.ts:9,37,54` currently *generate* images with sharp.
These become checked-in fixture files. Fixtures must be synthetic, per `AGENTS.md`.

### 2. Transactions — D1 has no interactive transactions

D1 offers only `batch()`: N statements known up front, applied atomically, with no branching on an
intermediate result. All three current transactions branch on a read.

| Method | Current | On D1 |
| --- | --- | --- |
| `createAnalysis` (`analysis.repository.ts:87`) | insert screenshot → insert analysis | `batch()` — two straight inserts, no branch |
| `finalizeCalendar` (`:148`) | find existing → return or create → confirm | insert, catch conflict |
| `finalizeVocabulary` (`:190`) | same | insert, catch conflict |

**Insert-then-catch-conflict.** `CalendarItem.analysisId` and `VocabularyItem.analysisId` are already
unique. Attempt the insert: on success you were first, so run the confirm; on unique-constraint
violation a finalize already happened, so read that row and return it. Identical idempotency
guarantee with no transaction, and strictly safer than the current code, where two concurrent
finalizes can both pass the existence check before either inserts.

The confirm writes (`analysis` status → `CONFIRMED`, screenshot `purgeAt` cleared) go in the same
`batch()` as the item insert so they remain all-or-nothing.

### 3. Schema mapping

| Postgres | D1 / SQLite | Consequence |
| --- | --- | --- |
| `@db.Uuid` + `@default(uuid())` | `TEXT` | Ids generated with `crypto.randomUUID()`; same v4 string shape |
| `Json` (`draft`, `reservedDraft`, `optionalFields`) | `TEXT`, JSON-serialized | No server-side JSON querying — none is used today; these are always read whole |
| `enum AnalysisKind`, `AnalysisStatus` | `TEXT` + `CHECK` | Database still enforces the value set; Zod already guards the boundary |
| `@db.Timestamptz(3)` | `INTEGER` epoch-ms | Instants preserved. `CalendarItem.timeZone` is a separate column and unaffected |
| `@updatedAt` | Set in application code | Drizzle has no Prisma-style hook |
| `onDelete: Cascade` | Supported | Requires foreign keys enabled |
| `@unique`, `@@index` | Supported | Unchanged; the unique constraints now carry idempotency |

Response shapes are intended to be unaffected. Timestamp serialization is the detail most likely to
drift and must be asserted in tests against the current NestJS output.

### 4. Screenshot storage and access

`ImageStorageService` writes to the local filesystem, which Workers does not have. Bytes move to R2;
the access model is unchanged.

`ScreenshotAccessService` mints a fresh 32-byte token on every single-item read, never on list
reads, stores its SHA-256 in the unique `Screenshot.accessTokenHash`, and the client returns it in
the `x-remna-screenshot-token` header (`calendar-item.controller.ts:42`). The Worker validates the
token against D1, reads the object from R2, and streams it back with
`Cache-Control: private, no-store`. Token comparison should be constant-time.

R2's free tier covers this comfortably and has no egress fees. Verify current limits before
relying on them.

### 5. Retention

`AnalysisCleanupService` runs `purgeExpiredDrafts()` at boot and hourly via `setInterval`. A Worker
isolate does not persist between requests, so the timer would never fire.

Replaced by a Cron Trigger and a `scheduled()` handler running the same purge logic — D1 rows and R2
objects deleted together, with `Screenshot.purgeAt` remaining the single source of truth for when
private data disappears. R2 bucket lifecycle rules were rejected for splitting the retention rule
across two systems.

### 6. AI calls — LangChain is kept (measured)

**Settled by the phase 1 spike: LangChain stays.** It bundles to **3.27 MiB uncompressed** against a
**64 MiB** limit — 5% of budget, roughly 20x headroom — and ran a real `gemini-3.5-flash-lite`
extraction on workerd unmodified.

Measured bundle sizes (`wrangler deploy --dry-run --outdir=dist`, wrangler 4.129.0):

| Variant | Uncompressed | gzip |
| --- | --- | --- |
| Hono only | 62 KiB | 16 KiB |
| Hono + LangChain agent path | 3351 KiB | 616 KiB |
| Hono + direct Gemini REST | 800 KiB | 129 KiB |
| Hono + zod and schemas, no client at all | 797 KiB | 128 KiB |

That last row is the one that settles it. The direct REST client is only ~2.3 KiB on top of zod —
nearly the entire "lightweight" variant *is* zod, which both paths need. The fallback bought
almost nothing.

The current limit is **64 MiB uncompressed on both Free and Paid, with no compressed size limit**
([Workers limits](https://developers.cloudflare.com/workers/platform/limits/)). This changed on
2026-09-04; earlier figures of 3 MB gzipped free / 10 MB paid are obsolete. The decision is robust
to that being wrong or reverted: 616 KiB gzip would have fit the old free-plan limit with ~5x
headroom too.

**`nodejs_compat` is not required.** The LangChain variant bundled byte-identically with and without
it and completed a real Gemini call with no compatibility flags. No `node:` imports survive
bundling. (Only the extraction path was exercised, not `defineTerm`.)

Startup time is the size-adjacent limit that actually bites — 1 second, and the docs warn that
consuming a large schema at the top level is a common cause of exceeding it. `wrangler check
startup` measured 49 ms window / 21 ms active for the LangChain variant. Comfortable, though
wrangler warns local CPU differs from Cloudflare's.

Keeping LangChain leaves `analysis-agent.service.ts` almost untouched: remove `@Injectable`, take
`GOOGLE_API_KEY` from `env` instead of `ConfigService`. Nothing else changes.

The reason to prefer that is migration hygiene rather than affection for the framework. This
migration already changes the runtime, the database, the ORM, the storage layer, and the image
validator at once. Its whole justification is behavioural parity. Swapping the AI client in the same
step means that if Gemini returns something unexpected during the parity check, the cause is
ambiguous. Keeping the agent identical removes one variable from the hardest component to debug.

**Fallback, no longer needed but recorded:** a direct `fetch` to the Gemini API, roughly 80 lines.
Kept here because it is the escape hatch if LangChain ever becomes a problem. What
LangChain actually supplies here is narrow — the model client, content-block to Gemini `parts`
conversion for the base64 image, structured-output plumbing, and the error normalisation that
`isRetryable` reads an HTTP status from. Note `createAgent` is called with `tools: []`; none of the
agent machinery is used.

Structured output is reproducible without LangChain in one line. `analysis.schemas.ts:16-24` warns
that the flat shape of `agentExtractionSchema` is load-bearing because `@langchain/google` converts
it with `toJsonSchema()` and sends it as Gemini's `responseJsonSchema`, which does not support
`const` — so a `z.discriminatedUnion` would break structured output silently. That coupling is
weaker than it reads: the guard at `analysis.schemas.spec.ts:83-88` uses Zod's own `toJSONSchema`,
so the fallback sends `responseJsonSchema: toJSONSchema(agentExtractionSchema)` directly and the
guard spec keeps passing unchanged. The real constraint is Gemini's schema keyword restrictions,
which apply on either path.

Either way these are framework-independent and port unchanged:

- `EXTRACTION_PROMPT` and `DEFINITION_PROMPT`
- `agentExtractionSchema`, `termDefinitionSchema`
- `withRetry` / `MAX_ATTEMPTS` / `ExtractionValidator` / `InvalidAgentOutputError`
- `ANALYSIS_MODEL = 'gemini-3.5-flash-lite'`

The `AnalysisAgent` interface stays either way, so the service layer and its tests are unaffected.
`GOOGLE_API_KEY` becomes a wrangler secret, with `.dev.vars` locally and gitignored.

### 7. Configuration

`src/config/environment.ts` loses `DATABASE_URL`, `PORT`, and `SCREENSHOT_STORAGE_PATH` — replaced
by bindings in `wrangler.toml`. `NODE_ENV`, `ENABLE_UNAUTHENTICATED_PRODUCT_API`, and
`GOOGLE_API_KEY` remain. Zod validation of the environment stays, moved to a per-request check of
`env`.

`LocalProductApiGuard` becomes Hono middleware with identical behaviour: 404 on every product route
unless the flag is true. The production ban on the flag stays.

## Open risk — mostly retired by the phase 1 spike

The original worry was that `POST /analyses` can block for roughly 125 seconds (`MAX_ATTEMPTS = 2` ×
`ATTEMPT_TIMEOUT_MS = 60_000`, `analysis-agent.service.ts:19-20`) and that base64-encoding plus
hashing a 10 MB image is CPU-expensive.

**Duration is not a limit.** The limits page is explicit: "There is no hard limit on duration for
HTTP-triggered Workers. As long as the client remains connected, the Worker can continue
processing." Individual subrequests carry no ceiling either — "There is no set time limit on
individual subrequests." And CPU time excludes network wait: "Waiting on network requests (such as
`fetch()` calls, KV reads, or database queries) does not count toward CPU time." So a 60-second
Gemini wait costs nothing against the CPU budget. A deliberate 125-second hold returned HTTP 200
locally at 125.005 s. Re-checked against the published limits on 2026-09-09; wording and numbers
unchanged.

**The 10 ms figure is CPU, not wall clock, and it is milliseconds.** That misreading has already
come back once. Two further traps in third-party write-ups: several blogs report a "30-second wall
time limit" on Paid, which conflates the default `cpu_ms` with duration and which the limits page
contradicts; and Error 524 (125 s, Enterprise-adjustable to 6,000 s) governs origin servers behind
the proxy, not Workers — the 524 page does not mention Workers at all.

**CPU is small, and can be made trivial.** base64 + SHA-256 of 10 MB measured ~160 ms using the
chunked `String.fromCharCode` approach, but workerd has a native
`Uint8Array.prototype.toBase64()` that is roughly 100x faster — 1–2 ms — taking the whole step to
~4–5 ms. Measured worst case end to end with a 9.7 MiB screenshot was ~10 seconds, not 125; the
125 is a timeout ceiling, not an expected latency.

**What replaces it as the open question: Free plan versus Paid.** CPU per HTTP request is 10 ms on
Free and 5 minutes on Paid (30 s default, raisable via `limits.cpu_ms`). Subrequests are capped at
50 per request on Free and 10,000 on Paid, raisable to 10M. Even the optimised ~5 ms of image work
leaves nothing for zod validation and routing inside a 10 ms budget, so **this design requires
Workers Paid if it is ever hosted**. That does not block anything now — the decision is
`wrangler dev` only — but it qualifies the "zero operations cost" motivation: the floor is Workers
Paid, not free.

**The runtime-update grace period is the only real duration risk.** The runtime updates a few times
per week and gives in-flight requests a 30-second grace period; a request still running when that
expires is terminated. Normal analyze latency (~10 s) is clear of it. A slow call in the 60–125 s
band that coincides with an update is not. This is not a predictable timeout to design around — it
is a small random chance of being cut off, and it cannot be measured before deploying.

**The client is likelier to time out than Cloudflare is.** OkHttp's default read timeout is 10 s, so
the Android analyze call needs its own derived client with a raised read timeout — already recorded
in `../android/PLAN.md` → API mapping. Mobile networks and carrier NAT also drop connections held
open for a minute or two, which no server-side setting can prevent.

**Escape hatch if any of the above bites: submit + poll.** Return 202 with a job id and let the
client poll for the result. That removes long-held connections, the grace-period risk and the
mobile-network drop in one move, at the cost of somewhere to hold the job — Durable Objects,
Workflows, or a queue — plus a client change. `../android/PLAN.md` already keeps the analyze call
behind a repository seam for exactly this. Current evidence does not justify building it; do not
pre-empt.

**Still unverifiable without deploying:** whether production actually holds a 125-second request
under real conditions, whether the Android client or a mobile network times out first, and the
practical effect of the 30-second runtime-update grace period. `wrangler dev` does not meter CPU at
all — a request burning ~152 ms of synchronous CPU returned 200 locally even with `cpu_ms` set to 5,
where production would return Error 1102. Local results prove the design is not obviously broken;
they do not prove it works in production.

## Phases

Ordered by risk, not by dependency. Each phase ends with something demonstrable.

1. ~~**Spike the timeout and the bundle.**~~ **Done.** Both questions answered: LangChain fits with
   ~20x headroom and needs no compatibility flags, and request duration is not a limit. See section 6
   and Open risk. Phase 5 is now nearly free. Spike sources are outside the repo and disposable.
2. **Header parser.** Pure function plus unit tests against synthetic PNG/JPEG/WebP fixtures,
   including truncated and mislabelled files. Written first because it has no dependencies and is
   verifiable in isolation. It can be dropped into the NestJS service to prove parity against sharp
   on the same inputs.
3. **Scaffold.** `worker/` with wrangler, Hono, Vitest + pool-workers, D1 and R2 bindings, and the
   health routes. `GET /api/health/live` and `/ready` working under `wrangler dev`, with `ready`
   probing D1.
4. **Schema and data layer.** Drizzle schema, generated migration, and the repository methods.
   Includes the two catch-conflict finalize paths and the `batch()` for `createAnalysis`, with tests
   that hammer concurrent finalize.
5. **Agent.** Port `analysis-agent.service.ts` as-is: drop `@Injectable`, read `GOOGLE_API_KEY` from
   `env`. Apply the two fixes found during the spike (see Port notes below).
6. **Routes.** All eleven, plus the OpenAPI document and the `ENABLE_UNAUTHENTICATED_PRODUCT_API`
   middleware.
7. **Cron.** `scheduled()` handler and the hourly trigger, tested through pool-workers.
8. **Parity check.** Run both servers and drive the Expo app against each, comparing responses
   endpoint by endpoint.
9. **Cut over.** Point Expo at the Worker, delete `nestjs-backend/`, update the documents listed
   below.

## Port notes from the spike

Small, concrete findings worth applying during the port rather than rediscovering later.

- **Use `Uint8Array.prototype.toBase64()`**, native in workerd, instead of the chunked
  `String.fromCharCode` loop. Roughly 100x faster: 1–2 ms versus 162 ms on 10 MB.
- **Hoist the base64 encoding out of the retry closure.** In `analysis-agent.service.ts`,
  `bytes.toString('base64')` sits inside the `withRetry` callback, so it is recomputed on every
  attempt — about 320 ms of wasted work on a retry with the naive encoder. This is a real
  inefficiency in the current NestJS code too, not something the migration introduces.
- **Raise the zod floor to `^4.5.0`.** The repo pins `^4.4.3`. Cloudflare's docs now warn that
  versions below 4.5.0 use substantially more memory per schema.
- **Pin `timeZone` behaviour in the parity tests.** Both LangChain and direct REST returned
  `timeZone: "GMT+7"` from the same fixture, which is not an IANA zone. That is existing behaviour
  rather than a migration defect, but the parity tests should assert it so the port does not
  silently change it.

## Contract parity checklist

Identical paths, request shapes, status codes, and error envelope `{ code, message, fieldErrors? }`
(`analysis-api.exception.ts`). All routes keep the `/api` prefix.

| Route | Notes |
| --- | --- |
| `POST /api/analyses` | Multipart `screenshot` + `context` JSON string, `Idempotency-Key` header, 10 MB / 1 file limit |
| `POST /api/analyses/:id/reservation` | Calendar only |
| `POST /api/analyses/:id/selection` | Vocabulary typed-word fallback |
| `POST /api/analyses/:id/finalize` | |
| `DELETE /api/analyses/:id` | 204 |
| `GET /api/calendar-items` · `/:id` | |
| `GET /api/calendar-items/:id/screenshot` | `x-remna-screenshot-token` header, `private, no-store` |
| `DELETE /api/calendar-items/:id` | 204, deletes the R2 object |
| `GET /api/vocabulary-items` · `/:id` · `/:id/screenshot` · `DELETE /:id` | Mirrors calendar |
| `GET /api/health/live` · `/ready` | Public |

## Out of scope

Unchanged from `AGENTS.md`: no authentication UX, no analytics, no CI, no backend deployment, no iOS
support. Nothing is deployed — `wrangler dev` only — so no hosted infrastructure approval is
required and no auth contract is designed here. `ENABLE_UNAUTHENTICATED_PRODUCT_API` keeps its exact
current meaning.

## Follow-ups at cutover

These name NestJS and will be stale:

- Root `PLAN.md` — describes the NestJS backend and the repository-local runtime folder in prose and
  in the flowchart. Its "LangChain agent" wording only becomes stale if phase 1 forces the rewrite.
- `README.md`
- `AGENTS.md` — the architecture and commands sections.
- Root `package.json` workspace entries.

## Undecided

- **Free plan versus Paid, if this is ever hosted.** The 10 ms CPU ceiling on Free cannot cover the
  image work plus validation, so the design has a Workers Paid floor. Not blocking while the
  decision is `wrangler dev` only, but it changes the cost story.
- Exact timestamp serialization in JSON responses; must be pinned by parity tests.
- Whether to keep the OpenAPI document after cutover. `expo/` is being replaced by `android/`
  (Jetpack Compose, per `AGENTS.md`), so a generated contract has more value than it did when a
  single TypeScript client was the only consumer.
