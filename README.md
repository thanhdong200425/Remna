# Remna

Remna is an Android-first application that turns screenshots into useful, structured actions. This repository contains the local-first foundation described in the [Remna MVP plan](https://app.notion.com/p/3bbb386fe87b81898fd3d8270ce95c0e).

## Repository layout

- `expo/` — Expo SDK 57, Expo Router, and the Android application (`com.dong.remna`).
- `backend/` — Supabase local development stack and the Deno/Hono `api` Edge Function.
- `nestjs-backend/` — independent NestJS API with its own Dockerized PostgreSQL database.

The current phase is infrastructure only. Screenshot sharing, analysis, persistence schemas, authentication UX, AI providers, deployment, and iOS are intentionally not implemented.

## Prerequisites

- Node.js 24 LTS. The repository pins this in `.nvmrc` and `.node-version`.
- Corepack with the Yarn version declared by each project.
- Docker Desktop or another Docker-compatible runtime for local Supabase.
- Expo Go on an Android device or an Android emulator.

A system Deno installation is optional. The backend project includes a project-local Deno binary for formatting, linting, type checking, and tests.

## Install

```bash
corepack enable
cp nestjs-backend/.env.example nestjs-backend/.env
yarn --cwd expo install --immutable
yarn --cwd backend install --immutable
yarn --cwd nestjs-backend install --immutable
```

Do not use the globally installed Yarn Classic version for this repository.

## Configure the Expo app

Copy the environment template:

```bash
cp expo/.env.example expo/.env
```

Start Supabase and run `yarn backend:status` to obtain the local API URL and publishable key, then place them in `expo/.env`. The Supabase client is lazy: the static foundation screen can start before credentials are configured, but any future Supabase call will fail with a clear configuration error.

Only `EXPO_PUBLIC_` values intended for an untrusted client may be placed in the Expo environment. Never place a service-role key or AI-provider key there.

## Run locally

Start the local Supabase stack:

```bash
yarn backend:start
```

Serve the API function with hot reload in a second terminal:

```bash
yarn dev:backend
```

Verify the API:

```bash
curl http://127.0.0.1:54321/functions/v1/api/health
```

Expected response:

```json
{ "status": "ok", "service": "remna-api" }
```

Start Expo in another terminal:

```bash
yarn dev:expo
```

Use Expo Go first. A custom development build is intentionally deferred until an incoming Android Share Sheet implementation requires native configuration.

Create a local production web export when needed:

```bash
yarn build:web
```

The generated site is written to `expo/dist/` and intentionally ignored by Git.

## Publish the landing page

The landing page deploys automatically to GitHub Pages after changes reach the `main` branch. The workflow builds the Expo web export and publishes it at:

<https://thanhdong200425.github.io/Remna/>

Before the first deployment, open the repository's **Settings → Pages** and set **Source** to **GitHub Actions**. Then push the workflow and landing-page changes to `main`, or run **Deploy landing page to GitHub Pages** manually from the repository's **Actions** tab.

Stop the backend when finished:

```bash
yarn backend:stop
```

## Run the independent NestJS backend

The NestJS service coexists with Supabase and does not share its database. Configure and start its PostgreSQL 17 container:

```bash
cp nestjs-backend/.env.example nestjs-backend/.env
yarn nestjs:db:start
yarn nestjs:db:migrate:deploy
```

Docker Compose uses the project name `remna-nestjs`, omits explicit container names, and exposes PostgreSQL only on `127.0.0.1:5433`. Repeating the start command reuses the same namespaced resources. The stop command preserves database data:

```bash
yarn nestjs:db:status
yarn nestjs:db:stop
```

Run the API separately:

```bash
yarn dev:nestjs
```

The default API URL is `http://127.0.0.1:3001`. Liveness is available at `/api/health/live`, PostgreSQL readiness at `/api/health/ready`, and non-production Swagger documentation at `/api/docs`. Expo is not connected to this API yet.

## Quality commands

```bash
yarn format
yarn format:check
yarn lint
yarn typecheck
yarn test
yarn check
```

`yarn check` dispatches to Expo, Supabase, and NestJS and runs their formatting, lint, strict type checking, tests, and build baselines. It does not require Docker. With the NestJS PostgreSQL service running, use `yarn nestjs:test:integration` for the real database readiness test. There are no Git hooks or backend deployment workflows in this phase.

## Hosted Supabase later

No hosted Supabase project is created or linked by this setup. When product contracts and deployment choices are approved, use the backend project to authenticate, link the selected project, review migrations, configure secrets, and deploy the `api` function. Do not run those operations against a remote project without explicit approval.

## Troubleshooting

- If Yarn reports a version mismatch, switch to Node 24 and run commands through Corepack.
- If Supabase cannot start, confirm Docker is running and ports `54320`–`54329` are available.
- If Expo cannot connect from a physical device, replace the loopback Supabase URL with the development machine's LAN address; do not commit that local value.
- If backend checks cannot resolve JSR dependencies, confirm network access and rerun `yarn --cwd backend typecheck`.
