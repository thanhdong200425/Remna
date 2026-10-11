# Remnas

Remnas is an Android-first application that turns screenshots into reviewed Android calendar events and saved vocabulary items. The implementation follows the [Remna MVP plan](https://app.notion.com/p/3bbb386fe87b81898fd3d8270ce95c0e).

## Repository layout

- `android/` — the app: Kotlin and Jetpack Compose, Share Sheet intake, screenshot picker, draft review, vocabulary word choice, and direct calendar integration.
- `nestjs-backend/` — NestJS API, LangChain/Gemini analysis, private local screenshot storage, and PostgreSQL metadata.
- `landing/` — the marketing page, built with Vite and deployed to GitHub Pages.

The Expo SDK 57 app this replaced was removed on 2026-09-16, once Compose reached parity with it. It is still readable at the `expo-parity` tag.

## Local development

Use Node 24 and the Corepack-managed Yarn version in this repository. Only use synthetic or sanitized screenshots during development.

1. Copy `nestjs-backend/.env.example` to `nestjs-backend/.env` and set `GOOGLE_API_KEY` to a paid Google AI API key. The key must remain server-only. `GOOGLE_AI_MODEL` is the Gemini model that reads screenshots; change it there to use another model.
2. Start PostgreSQL and apply migrations:

   ```sh
   yarn nestjs:db:start
   yarn nestjs:db:migrate:deploy
   ```

3. Run `yarn dev:nestjs` in one terminal.
4. Build and install the app from `android/`: `./gradlew installDebug`. The debug base URL is generated at build time from the host's LAN IP, so a phone on the same Wi-Fi reaches the backend without configuration.
5. For the marketing page, `yarn dev:landing`.

The product API is intentionally unauthenticated only when `ENABLE_UNAUTHENTICATED_PRODUCT_API=true` in local development. Production configuration rejects that setting.

## Feature behavior

Users can share one PNG, JPEG, or WebP image (up to 10 MB and 25 megapixels) from the Android Share Sheet or choose it in-app. Remnas uploads it synchronously and asks Gemini 3.5 Flash Lite, through a LangChain agent, to classify the screenshot and extract one action from it.

A calendar screenshot returns one draft; the user reviews the required fields before Remnas creates the Android calendar event. A vocabulary screenshot returns up to four candidate terms with the sentence they appear in; the user taps the word they meant, or types one that was not listed, then reviews the card before Remnas saves it. Definitions, examples, and parts of speech are written in English; the term itself is kept as it appears.

Confirmed items and screenshots remain until the user deletes them; abandoned drafts are purged after 24 hours.

Run `yarn verify` after changes. Docker-backed database verification is available through `yarn nestjs:test:integration`.
