# Remnas repository instructions

## Product boundaries

- Remnas is Android-first and English-first. Vietnamese is supported since 2026-11-19 (app UI, AI output, sign-in email, `remnas.app/vi/`); see "Vietnamese" in `android/PLAN.md`. iOS is outside the MVP
- The primary future trigger is the Android Share Sheet, with in-app screenshot selection as a secondary path.
- Do not invent product behavior, API contracts, schemas, retention policies, or UX that the source or user has not approved. Ask when a choice materially affects the product or do not know some changes (Use tool to ask, for example with Claude Code, use AskQuestionTool to ask rather than normal questions in chat

## Architecture

- `android/` is the Jetpack Compose application. It has its own `CLAUDE.md` / `AGENTS.md` and `PLAN.md`; read them before working there.
- `landing/` is the marketing page, extracted from that app when it was removed. Plain React DOM with Vite and TypeScript — it never used React Native. It is deployed to GitHub Pages at `/Remna/` by `.github/workflows/deploy-pages.yml`, on every push to `main`.
- New product work belongs in `android/`. `landing/` changes only when the marketing copy or the page itself changes.
- `nestjs-backend/` is an independent NestJS service with its own PostgreSQL database. It has its own `CLAUDE.md` / `AGENTS.md`; read them before making changes

## Commands and quality

- Use Node 24 and Yarn classic (`yarn@1.22.22` via Corepack), which I already installed globally.
- `landing/` uses Vite, strict `tsc` and Vitest. `yarn --cwd landing verify` runs all three. A change there is not finished until `yarn build:web` passes, because that build is what GitHub Pages publishes.
- Add or update tests for changed behavior. Keep functions idempotent and validate every external boundary before persistence.

## Security and privacy

- Never commit secrets. Never put a service-role, database, or AI-provider key anywhere a client bundle can reach it — in `landing/` that means anything Vite inlines, which is every `VITE_` variable and every literal in `src/`.
- Never use real user screenshots with a free AI tier that may retain or use inputs for product improvement. Development fixtures must be synthetic or sanitized.
- Treat screenshots and analysis results as private user data. Use signed access and explicit lifecycle policies when storage is implemented.
- Do not deploy hosted infrastructure without explicit approval.

## Scope exclusions

- Firebase Analytics is in scope since 2026-10-31; see `android/docs/firebase-analytics.md`. CI and iOS remain excluded from the calendar screenshot slice.
- Firebase Crashlytics is in scope since 2026-11-17; see `android/docs/firebase-crashlytics.md`.
- The Compose migration additionally excludes dark mode and offline support.
- Backend deployment (staging at `staging.remnas.app`) and Play release infrastructure are in scope since 2026-10-14. See `nestjs-backend/docs/staging-runbook.md` and `nestjs-backend/docs/play-billing-setup.md`.
- Preserve these exclusions unless the user explicitly expands the scope.

## Cloud Agent

On a booted agent, Postgres listens on `127.0.0.1:5433`, Redis on `127.0.0.1:6380`, the API on `http://127.0.0.1:3001`, and the landing page on `http://127.0.0.1:5173`. `yarn nestjs:db:start` and `yarn nestjs:db:migrate:deploy` are idempotent. Docker is already running; this VM has no systemd, so do not try to `systemctl start docker`.

`node` and `yarn` on `PATH` are Node 24 and Yarn 1.22.22 from `/usr/local/bin`. The Android SDK is `/opt/android-sdk` (platform `android-37.2`, build-tools `37.0.0`). `android/local.properties` is gitignored and points `sdk.dir` there. JVM unit tests are `cd android && ./gradlew :app:testDebugUnitTest`. The environment does not start an emulator. A debug APK calls this machine's LAN address unless `debug.apiBaseUrl` in that file is an http(s) URL ending in `/api/`.

`nestjs-backend/.env` is created from `.env.example` when it is missing. That file is enough for health checks and local email-code sign-up (`EMAIL_TRANSPORT=console` prints the code in the API log). Screenshot analysis needs a paid `GOOGLE_API_KEY` in that file. Do not commit it.
