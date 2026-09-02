# Remna

Remna is an Android-first application that turns calendar screenshots into reviewed Android calendar events. The implementation follows the [Remna MVP plan](https://app.notion.com/p/3bbb386fe87b81898fd3d8270ce95c0e).

## Repository layout

- `expo/` — Expo SDK 57, Expo Router, Android Share Sheet intake, screenshot picker, draft review, and direct calendar integration.
- `nestjs-backend/` — NestJS API, LangChain/Gemini analysis, private local screenshot storage, and PostgreSQL metadata.

## Local development

Use Node 24 and the Corepack-managed Yarn version in this repository. Only use synthetic or sanitized screenshots during development.

1. Copy `nestjs-backend/.env.example` to `nestjs-backend/.env` and set `GOOGLE_API_KEY` to a paid Google AI API key. The key must remain server-only.
2. Copy `expo/.env.example` to `expo/.env`. The provided `10.0.2.2` URL connects an Android emulator to the host backend.
3. Start PostgreSQL and apply migrations:

   ```sh
   yarn nestjs:db:start
   yarn nestjs:db:migrate:deploy
   ```

4. Run `yarn dev:nestjs` in one terminal.
5. Run `yarn --cwd expo android` to create/install the local Android development build, then use `yarn dev:expo` for later Metro sessions.

The product API is intentionally unauthenticated only when `ENABLE_UNAUTHENTICATED_PRODUCT_API=true` in local development. Production configuration rejects that setting.

## Feature behavior

Users can share one PNG, JPEG, or WebP image (up to 10 MB and 25 megapixels) from the Android Share Sheet or choose it in-app. Remna uploads it synchronously, asks Gemini 3.5 Flash Lite through a LangChain agent for one calendar draft, and requires the user to review required fields before creating an Android calendar event. Confirmed events and screenshots remain until the user deletes them; abandoned drafts are purged after 24 hours.

Run `yarn check` after changes. Docker-backed database verification is available through `yarn nestjs:test:integration`.
