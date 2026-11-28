# Status history

- Decided: not a decision file. Dated status and progress notes moved from memory on 2026-11-27, newest first.
- For the current plan and kill criteria see `three-week-test.md`.

## 2026-11-28

- 3-week test: the user dropped Facebook/Zalo group posts and all 1:1 messages. Tinhte was dropped too. Short video, Product Hunt, Show HN, Indie Hackers and launch directories stay. The decision-day target changed from at least 40 users to at least 20 users. Details in `three-week-test.md`.

## 2026-11-27

- 3-week test: the user reversed part of the 2026-11-25 postponement. Free outreach, listing edits and a Data safety fix were chosen. No Google Ads. Details in `three-week-test.md`.
- Funnel read (28 days to 11-25): 8.18K impressions, about 51 listing visitors, 11 installs, 5 first opens, 2 retained at 7 days (see `analytics-findings.md`).
- Subscription: the user says billing and the subscription purchase were already tested by them (see `subscription.md`).
- Drafts `marketing/data-safety-draft-2026-11-27.md` and `marketing/play-listing-draft-2026-11-27.md` were written by subagents (untracked).
- Todoist section "Remnas" was created with tasks R1 to R4 and a weekly check.

## 2026-11-25

- PR #24 (`feature/signed-out-demo`) merged: the signed-out sample demo and the Test Lab exclusion for Analytics.
- vc10 AAB (R8 on for the first time) built in `~/Desktop/Remnas vc10`. The user uploaded it to production and sent it for Google review. Next upload: vc11.
- Play Console traffic read for the last 28 days (see `analytics-findings.md`). Explore traffic from India, Bangladesh, Pakistan, Ethiopia, zero search, 11 installs.
- The user postponed ASO and other channel work until after 2026-12-15 (reversed on 2026-11-27).

## 2026-11-24

- The user chose the 3-week go/no-go test (2026-11-25 to 2026-12-15). Entertainment videos were stopped (see `three-week-test.md`, `marketing-videos.md`).

## 2026-11-23

- What-if episode 2 FINAL rendered (38.2 s) and published on YouTube Shorts (commit `cb9794b`, not pushed). Check 48 h metrics vs episode 1.
- `~/Desktop/Remnas Video` was reorganized into one folder per video.
- The long YouTube channel idea was parked (see `youtube-long-channel.md`).

## 2026-11-22

- PR #23 merged and live: landing buttons go to Google Play with UTM. The waitlist was removed (see `landing-page.md`).
- The GA4 funnel "Funnel - new users" was built by the user. First numbers 12, 9, 4, 3, 2, 1 (see `analytics-findings.md`).

## 2026-11-20

- PR #21 merged. Backend `f087c73` deployed (PR #20 + #21, Vietnamese). RAM on the host was 85.7%.
- vc9 release AAB built (versionCode 9). Full rollout kept.
- PR #22 merged: R8 on for release, from vc10.

## 2026-11-19

- Vietnamese version: PR #20 merged (see `vietnamese-version.md`).
- Video series "The Screenshot Files": scripts, voices and music chosen. Previews rendered (see `marketing-videos.md`).
- The user chose to run `yarn eval:kinds` on Gemini, not Claude, for cost (see `ai-provider.md`).

## 2026-11-18

- What-if episode 1: FINAL rendered and published on TikTok and YouTube Shorts. The user bought ElevenLabs Starter.
- TikTok reference analysis (`@you.versus.world`).

## 2026-11-17

- PR #17 merged: Claude Haiku 5.5 is the main AI provider, live in production the same day. PR #18 (startup provider log) merged (see `ai-provider.md`).
- Crashlytics added: PR #19 merged. Release 8.0 (vc8) uploaded to production, waiting for Google review (see `crashlytics.md`).
- Animated short "LATER stamp" built (46.1 s). Start of the What-if video (see `marketing-videos.md`).

## 2026-11-16

- AI evals on synthetic screenshots: Gemini 63/64 chosen, Claude 60 and 62/64 (before the review-field fix). A Gemini full run got HTTP 503 on 29 of about 146 calls (see `ai-provider.md`).

## 2026-11-10

- Testers Community report reviewed. 4 items built and shipped in 7.0 (versionCode 7), uploaded to closed testing and waiting for review (see `tester-feedback-2026-11.md`).

## 2026-10-31

- Firebase Analytics came into scope (the tracking plan is in `android/docs/firebase-analytics.md`).

## 2026-10-28

- Paywall redesign (layout C2): commit `9ec738d`, branch `feature/paywall-redesign`, PR #14 (see `subscription.md`).

## 2026-10-14

- Subscription step 1 built and committed on `feature/subscription` (4 commits). Step 2 (Play Billing, Pub/Sub, Resend, staging runbook) built on `feature/play-billing` (4 commits, not pushed). No real purchase tested yet at that time.
- Staging at `staging.remnas.app` came into scope (see `backend-hosting.md`).
- First upload failed because the Play Console app had the package `com.dong.remna`. A new Play app `com.dong.remnas` was created.
- Nav bar change merged into `feature/notes` (a worktree branch was merged into the branch of the main checkout, with the user's approval of committing the open changes first).

## 2026-10-13

- Category step 5 (notes and links) built on branch `feature/notes`, in the working tree, not committed. Backend, Android, landing and docs were done, and every automated check passed.
  - Two checks could not finish because the Gemini key reached its day limit: one full `yarn eval:kinds` run with the final prompt (64 cases), and the app flow on the AVD `Pixel_10_Pro_XL`.
  - On the device, the switch from an event draft to "Note" failed before a prompt fix. It was not seen working after the fix.
  - The user asked for the colour page to be deleted when done. It was deleted, with the temporary database, the Redis test keys, the debug install and the synthetic pictures. Three screenshot folders `~/Desktop/verify-change-android-20261013-*` stayed until the user said "done".
- Home redesign (option A) built (see `home-screen.md`).
- New Play Store images built (see `play-store-listing.md`).
- PR #7 created with `gh pr create`.

## 2026-10-12

- Category step 3 (places and contacts) started. Staging was postponed until all features are built (see `category-expansion.md`, `backend-hosting.md`).

## 2026-10-11

- Onboarding direction B merged into `main` (PR #1, merge commit `925a2ba`, see `onboarding.md`).
- Category step 2 (Anki and text export) built and merged. AnkiDroid 2.25.1 was installed by the user on the `Pixel_10_Pro` AVD.
- The user asked for a staging version and gave the email provider answers (see `backend-hosting.md`).

## 2026-10-10

- Category expansion decisions. Step 1a built (commit `ad74ae4`, branch `feature/generic-item-table`). Step 1b built (branch `feature/kind-switch`).
- The target user moved from parents to young people / young working adults (see `positioning-and-target-user.md`).

## 2026-10-07

- The app was renamed to Remnas (see `app-name.md`). The landing page went live at `remnas.app`.

## 2026-09-25

- Backend deployment on EC2 came into scope (see `backend-hosting.md`).
- The quality script was renamed from `check` to `verify` in the root, `landing/` and `nestjs-backend/` package.json files.

## 2026-09-23

- Cloudflare Workers migration deferred (see `backend-hosting.md`).
- An old onboarding was committed (`0364eb2`) and never merged. Parts of it were reused later (see `onboarding.md`).
