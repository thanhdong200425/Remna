# Remna repository instructions

## Product boundaries

- The product source of truth is the [Remna MVP plan](https://app.notion.com/p/3bbb386fe87b81898fd3d8270ce95c0e).
- Remna is Android-first and English-first. iOS is outside the MVP unless explicitly requested.
- The primary future trigger is the Android Share Sheet, with in-app screenshot selection as a secondary path.
- Do not invent product behavior, API contracts, schemas, retention policies, or UX that the source or user has not approved. Ask when a choice materially affects the product.

## Architecture

- `expo/` is the Expo SDK 57 application. Use Expo Router, strict TypeScript, native React Native styles, and Expo Go until native configuration is required.
- Route files belong in `expo/src/app/`. Keep components, hooks, types, constants, and integrations outside the route directory. Use kebab-case filenames and the `@/` alias.
- `backend/` is the Supabase project. Keep HTTP routing thin and place future business logic behind services, repositories, and provider adapters.
- The public health route is the only unauthenticated API route. Future user-data routes must use explicit Supabase authentication and authorization.
- `nestjs-backend/` is an independent NestJS service with its own PostgreSQL database. Keep controllers thin and place future behavior behind modules, services, repositories, and provider adapters.
- The NestJS liveness and readiness routes are public. Do not add NestJS user-data routes until their authentication and authorization contract is explicitly approved.

## Commands and quality

- Use Node 24 and the Corepack-managed Yarn version in `package.json`; do not use npm, pnpm, Bun, or Yarn Classic.
- Run `yarn check` after code changes. Use `yarn format` before handing off work that changes formatted files.
- Expo uses ESLint, Prettier, strict `tsc`, Jest, and React Native Testing Library.
- Edge Functions use Deno formatting, linting, strict checking, and `Deno.test`.
- NestJS uses strict TypeScript, ESLint, Prettier, Jest, Supertest, Prisma migrations, and a separate Docker-dependent PostgreSQL integration test.
- Add or update tests for changed behavior. Keep functions idempotent and validate every external boundary before persistence.

## Security and privacy

- Never commit secrets or place service-role, database, or AI-provider keys in `EXPO_PUBLIC_` variables.
- Never use real user screenshots with a free AI tier that may retain or use inputs for product improvement. Development fixtures must be synthetic or sanitized.
- Treat screenshots and analysis results as private user data. Use signed access and explicit lifecycle policies when storage is implemented.
- Do not create, link, migrate, reset, or deploy a hosted Supabase project without explicit approval.

## Scope exclusions

- The current foundation does not include authentication UX, product database schemas, storage buckets, AI analysis, screenshot ingestion, analytics, CI, backend deployment, or iOS support.
- Preserve these exclusions unless the user explicitly expands the scope.
