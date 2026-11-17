# Remnas NestJS Backend

NestJS API for Remnas. It owns the local PostgreSQL database, private screenshot storage, and LangChain screenshot analysis boundary (Gemini and Claude).

## Prerequisites

- Node.js 24
- Corepack with the Yarn version declared in `package.json`
- Docker Desktop or another Docker-compatible runtime

## Configure

```bash
cp .env.example .env
yarn install --frozen-lockfile
```

The example configuration is only for local development. Do not reuse its password outside a local machine.

## AI provider and fallback

Claude is the main provider and Gemini is the fallback. Set this in `nestjs-backend/.env`:

```dotenv
AI_PROVIDER=claude
AI_FALLBACK_ENABLED=true
CLAUDE_API_KEY=<Claude Console API key>
CLAUDE_AI_MODEL=claude-haiku-5-5
GOOGLE_API_KEY=<paid Gemini API key>
GOOGLE_AI_MODEL=gemini-3.5-flash-lite
```

- `AI_PROVIDER` accepts `claude` or `gemini`. The code default is `gemini`, so an old `.env`
  without this line keeps working.
- Set `CLAUDE_API_KEY` before `AI_PROVIDER=claude`. Without the primary key, every analysis
  fails. A missing primary key does not fall back.
- Keep both keys server-side. The Gemini key must be paid: as the fallback, it also gets real
  user screenshots.

How Claude is called:

- `@langchain/anthropic`, one forced tool call, thinking off, low effort. Gemini uses
  `@langchain/google`.
- Not native JSON schema output: it allows at most 16 nullable or union fields. The extraction
  schema has 32, so the API answers 400 to it.
- Tool input is not limited to the schema while the model writes it. `invokeClaude` validates the
  raw tool input with Zod. Before that, `dropUnknownReviewFields` removes names that are not
  calendar fields from `needsReviewFields`.
- The outbound image copy is resized only above 8,000 px per edge or 10 MB after base64. The
  stored original and the upload API do not change.

Every operation (new analysis, kind switch, typed-word lookup) starts with the selected provider.
The next attempt uses the other provider when fallback is on, its key is set, and the first
attempt got one of these:

- HTTP 402, 408, 429 or 5xx;
- a Claude 400 that says the credit balance is too low or a spend limit is reached;
- a network error or a timeout;
- a Claude refusal (`stop_reason: refusal`).

These do not switch: invalid credentials, permissions, model names, ordinary 400s, a missing
primary key. Invalid output is tried again on the same provider.

Time and attempts:

- At most **two attempts in total**, each with a 60-second timeout. A fallback does not add an
  attempt or take another scan.
- A second try on the same provider after 429, 5xx, a network error or a timeout waits 1.5 s
  first (`SAME_PROVIDER_RETRY_DELAY_MS`). A switch to the other provider does not wait.
- No failure is remembered between operations.
- `Analysis.model` stores the model that answered a new analysis. No migration is needed.
- Logs hold provider, model, token counts and fixed error metadata. They never hold keys,
  prompts, screenshots, generated text or raw provider errors.

Restart the backend after changing `.env`. For the existing VPS deployment:

```sh
cd /home/ubuntu/Remna
bash nestjs-backend/deploy/deploy.sh --force
pm2 logs remnas-api --lines 50 --nostream | grep 'AI provider'
```

At start the backend logs one line with the providers in use, for example:

```text
[LangChainAnalysisAgent] AI provider: claude (claude-haiku-5-5), fallback: gemini (gemini-3.5-flash-lite)
```

- `fallback: off` means `AI_FALLBACK_ENABLED=false`. `off (gemini has no API key)` means the
  fallback key is missing or still a `replace-with-` value.
- A primary with no key logs a warning: `... has no API key, so every analysis fails`.
- The line has names and models only, never a key.

Measure each provider alone with the synthetic test set (paid API calls, no real screenshots).
From the repository root:

```sh
AI_PROVIDER=claude AI_FALLBACK_ENABLED=false yarn --cwd nestjs-backend eval:kinds
AI_PROVIDER=gemini AI_FALLBACK_ENABLED=false yarn --cwd nestjs-backend eval:kinds
```

## Run locally

Start the namespaced PostgreSQL and Redis services:

```bash
yarn db:start
```

Compose uses the fixed project name `remna-nestjs`, does not set `container_name`, binds PostgreSQL to `127.0.0.1:5433`, and binds Redis to `127.0.0.1:6380`. Redis keeps only short-lived auth data (rate limits, email codes, pending sign-ups) and writes nothing to disk. Repeating `yarn db:start` updates or reuses the same service rather than creating duplicate containers. `yarn db:stop` removes the Compose container and network but preserves the database volume.

Apply the committed empty baseline migration and start NestJS in watch mode:

```bash
yarn db:migrate:deploy
yarn start:dev
```

The API listens on `http://127.0.0.1:3001` by default:

- `GET /api/health/live` returns `200 OK` with `OK`.
- `GET /api/health/ready` returns `200 OK` with `READY`, or `503 Service Unavailable` with `NOT_READY` when PostgreSQL cannot be reached.
- `/api/docs` serves Swagger UI outside production.
- `/api/docs-json` serves the OpenAPI document outside production.

CORS is disabled on purpose. Authentication follows [`docs/auth-contract.md`](docs/auth-contract.md). With `EMAIL_TRANSPORT=console`, email codes are printed to the server log instead of being sent.

## Database workflow

```bash
yarn db:status
yarn db:migrate
yarn db:migrate:deploy
yarn prisma:generate
yarn db:stop
```

Use `db:migrate` while developing an approved schema change. Use `db:migrate:deploy` to apply existing migrations without generating a new one.

## Quality

```bash
yarn format
yarn verify
```

`yarn verify` runs formatting checks, linting, strict type checking, unit tests, mocked end-to-end tests, and a production build without requiring Docker.

The Yarn `resolutions` in `package.json` pin `body-parser` to 2.4.0 and `multer` to 2.5.0 for their HTTP parser and upload security fixes. The NestJS Express adapter requires at least 11.2.8 to map the patched Multer's upload errors correctly; that version still pins an older Multer, so adding the patched package as a direct dependency alone would leave the adapter's copy vulnerable. Keep these resolutions until the resolved Express and NestJS adapter dependencies include the fixes, then check the installed dependency tree and run `yarn verify` before removing them.

The remaining security resolutions keep `qs` at 6.17.1, Zod (including LangChain's copy) at 4.6.7, and Swagger's `js-yaml` at 5.4.1. The YAML override is scoped to Swagger because the build tools use other major versions. Sharp requires at least 0.35.5 for its bundled librsvg fix; deploy with the committed lockfile and the matching platform packages so the native libraries are updated too.

With PostgreSQL and Redis already running, run the integration tests separately. They use Redis logical database 15 and flush it:

```bash
yarn test:integration
```
