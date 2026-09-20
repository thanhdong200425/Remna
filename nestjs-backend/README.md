# Remna NestJS Backend

NestJS API for Remna. It owns the local PostgreSQL database, private screenshot storage, and LangChain/Gemini calendar analysis boundary.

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

## Run locally

Start the namespaced PostgreSQL service:

```bash
yarn db:start
```

Compose uses the fixed project name `remna-nestjs`, does not set `container_name`, and binds PostgreSQL to `127.0.0.1:5433`. Repeating `yarn db:start` updates or reuses the same service rather than creating duplicate containers. `yarn db:stop` removes the Compose container and network but preserves the database volume.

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

CORS is intentionally disabled. No product tables, authentication, storage, queues, or external providers are configured.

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
yarn check
```

`yarn check` runs formatting checks, linting, strict type checking, unit tests, mocked end-to-end tests, and a production build without requiring Docker.

With PostgreSQL already running, verify real database readiness separately:

```bash
yarn test:integration
```
