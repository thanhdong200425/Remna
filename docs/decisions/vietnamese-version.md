# Vietnamese version

- Decided: 2026-11-19 (interview), updated 2026-11-20 and 2026-11-25
- Scope change: the repo `CLAUDE.md` said English-first. This is an explicit scope expansion by the user. The build details are in `android/PLAN.md`, section "Vietnamese".

## Decisions (interview on 2026-11-19)

- Worktree `vietnamese-app-version-0d2c2f`. Plan file: `fancy-kindling-noodle.md`. Built and merged as PR #20 (2026-11-19). The user reviewed all strings and device screens.
- Target: young people in Vietnam.
  - Why: an open Vietnamese market, easy tests with friends, and Vietnamese TikTok marketing (see `marketing-videos.md`).
- Price: keep $4.99 / $29.99 with Google auto-conversion (about 120–130k VND per month). Check the numbers later (see `subscription.md`).
- Same app `com.dong.remnas`. The default is the device language, plus a Language option in app settings (per-app language).
- User idea (2026-11-19): a small language picker in onboarding, pre-selected from the device language, so the language is known before sign in (OTP email).
  - Placement chosen: a small button in a corner of the first intro page (no extra step).
  - The backend OTP request needs a `locale` field.
- Landing `/vi`: a multi-page Vite build (`vi/index.html`). Keep `base: "./"`. Fix `asset()` for the sub-path.
- Scope: app UI (about 353 strings), Play Store listing, landing at `remnas.app/vi` with an EN/VI switch, OTP email and notifications, Vietnamese onboarding samples.
- Onboarding samples: made-up Vietnamese-style apps (chat, delivery). No real Zalo or Shopee names or logos (Play IP / impersonation policy).
- AI output follows the app language: notes, summaries and Anki definitions in Vietnamese. Names and addresses stay as in the screenshot. This needs a backend prompt change (definitions were forced to English).
- Tone: "bạn", friendly. Keep English for "Remnas Pro", target app names (Google Calendar, Anki and so on), and common words like "screenshot".
- Claude translates, the user reviews.
- Release: straight to production as vc9.
- Add a Firebase user property for the app language (vi / en).

## State on 2026-11-20

- PR #21 (`fix/vietnamese-display`, merged 2026-11-20):
  - Vietnamese date order, duration units, reminder chip padding.
  - Part of speech stays English with translated labels (a prompt change).
- Gemini full eval on the PR #20 code: chosen 67/67, forced 31/32, 3 vi cases pass (see `ai-provider.md`). The eval was not run again after the PR #21 prompt change.
- Play listing: `android/docs/play-listing-vi.md`.
  - App name kept "Remnas: Screenshot thành việc". The user's idea "…thành hành động" is 34 characters, over the 30 limit.
  - Vietnamese store images in `~/Desktop/Remnas Play Store/vi/`, made with `SHOT_LANG=vi ./render.sh ../vi` and screens from `source/capture/StoreShotsCaptureVi.kt` (Pixel_10_Pro, `-read-only`, port 5560). The user uploads text and images.
- 2026-11-20: PR #21 merged, backend `f087c73` deployed, vc9 release AAB built from `f087c73`.
  - Signed with the upload key, versionCode 9 / 9.0. Folder `~/Desktop/Remnas vc9/` with release notes en-US and vi-VN. The user uploads it.
  - `android/local.properties` in the main checkout now says 9, so the next upload is vc10.
- 2026-11-20: the user kept full rollout for vc9 (managed publishing was off).
- 2026-11-20: R8 turned on for release in PR #22 (merged). It applies from vc10. It also clears the Play "DEX code optimization" warning (fix by Feb 2027).
- 2026-11-25: vc10 uploaded (demo before Sign in, R8). Next upload: vc11 (see `three-week-test.md`).

## Open

- Landing fonts DM Sans and DM Mono lack some Vietnamese glyphs (open choice).
