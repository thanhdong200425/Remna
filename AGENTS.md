# Remna repository instructions

## Product boundaries

- The product source of truth is the [Remna MVP plan](https://app.notion.com/p/3bbb386fe87b81898fd3d8270ce95c0e).
- Remna is Android-first and English-first. iOS is outside the MVP unless explicitly requested.
- The primary future trigger is the Android Share Sheet, with in-app screenshot selection as a secondary path.
- Do not invent product behavior, API contracts, schemas, retention policies, or UX that the source or user has not approved. Ask when a choice materially affects the product.

## Architecture

- `android/` is the Jetpack Compose application and the app Remna is migrating to. It has its own `CLAUDE.md` and `PLAN.md`; read them before working there.
- `expo/` is the Expo SDK 57 application being replaced. It stays as the parity reference until Compose reaches it, and it is still the source of truth for product behavior. Use Expo Router, strict TypeScript, native React Native styles, and Expo Go until native configuration is required.
- Route files belong in `expo/src/app/`. Keep components, hooks, types, constants, and integrations outside the route directory. Use kebab-case filenames and the `@/` alias.
- Do not add features to `expo/` unless asked. New product work belongs in `android/`.
- `nestjs-backend/` is an independent NestJS service with its own PostgreSQL database. Keep controllers thin and place future behavior behind modules, services, repositories, and provider adapters.
- The NestJS liveness and readiness routes are public. The calendar product API may be unauthenticated only behind its explicit local-development flag; future hosted user-data routes require an approved authentication and authorization contract.

## Commands and quality

- Use Node 24 and the Corepack-managed Yarn version in `package.json`; do not use npm, pnpm, Bun, or Yarn Classic.
- Run `yarn check` after code changes. Use `yarn format` before handing off work that changes formatted files.
- Expo uses ESLint, Prettier, strict `tsc`, Jest, and React Native Testing Library.
- Android uses Gradle, ktlint through Spotless, JUnit with hand-written fakes, and Compose UI tests. Run `./gradlew assembleDebug testDebugUnitTest spotlessCheck` from `android/` after code changes; `yarn check` does not cover it.
- NestJS uses strict TypeScript, ESLint, Prettier, Jest, Supertest, Prisma migrations, and a separate Docker-dependent PostgreSQL integration test.
- Add or update tests for changed behavior. Keep functions idempotent and validate every external boundary before persistence.

## Security and privacy

- Never commit secrets or place service-role, database, or AI-provider keys in `EXPO_PUBLIC_` variables.
- Never use real user screenshots with a free AI tier that may retain or use inputs for product improvement. Development fixtures must be synthetic or sanitized.
- Treat screenshots and analysis results as private user data. Use signed access and explicit lifecycle policies when storage is implemented.
- Do not deploy hosted infrastructure without explicit approval.

## Scope exclusions

- The current calendar screenshot slice does not include authentication UX, analytics, CI, backend deployment, or iOS support.
- The Compose migration additionally excludes Play release infrastructure, dark mode, and offline support.
- Preserve these exclusions unless the user explicitly expands the scope.
