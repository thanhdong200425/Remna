# Remna

Remna is an Android-first application that turns screenshots into useful, structured actions. This repository contains the local-first foundation described in the [Remna MVP plan](https://app.notion.com/p/3bbb386fe87b81898fd3d8270ce95c0e).

## Repository layout

- `expo/` — Expo SDK 57, Expo Router, and the Android application (`com.dong.remna`).
- `backend/` — Supabase local development stack and the Deno/Hono `api` Edge Function.
- `nestjs-backend/` — independent NestJS API with its own Dockerized PostgreSQL database.

The current phase is infrastructure only. Screenshot sharing, analysis, persistence schemas, authentication UX, AI providers, deployment, and iOS are intentionally not implemented.
