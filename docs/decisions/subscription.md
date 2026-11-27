# Remnas Pro subscription

- Decided: 2026-10-13 to 2026-10-28 (price kept for Vietnam on 2026-11-19)
- The design and build details are in `android/PLAN.md`, section "Remnas Pro", and root `PLAN.md`, "Subscription: Remnas Pro".

## Background

- On 2026-10-13 the user asked for a new Profile screen and a paywall screen to sell a subscription.
- A research page was written: `~/Desktop/Remnas Subscription Research/index.html`. It has prices, a profit calculator, Mobbin references in `refs/`, and four proposed screens. The user asked for an HTML file, not an artifact.

## Decisions of 2026-10-14 (answers to 8 questions)

- Price: option B. $4.99 per month, $29.99 per year.
- Free limit: 3 scans per week, reset weekly. (The proposal was 15 per month.)
- Trial: 7 days free, on the yearly plan only.
- Pro limit: visible to the user, 30 scans per week.
  - Not final. Own words: "I'm still considering about the fee for AI services, and margin".
- Kind switch: counts as a scan. (The proposal was that it does not.)
- Market: one world-wide price first. No Vietnam price at launch.
  - 2026-11-19: keep $4.99 / $29.99 with Google auto-conversion for Vietnam (about 120–130k VND per month). Check the numbers later (see `vietnamese-version.md`).
- Profile: the Raycast layout from Mobbin. A Pro banner with a button, a usage bar, then grouped rows.
  - Rows to build: privacy policy, terms, user settings, subscription, help and feedback.
- Plan name: "Remnas Pro".

### Later on 2026-10-14 (picked from options)

- Billing: Google Play Billing directly, no RevenueCat. The NestJS backend checks purchases with the Google Play Developer API.
- Build order: screens + backend scan limit first, with a fake billing class in debug builds. Real Play Billing is a second step, when a Play Console app exists.
- User settings screen: Account (email, sign-in method, Sign out, Delete account move there from the Profile tab) and an editable display name (new server field). Not picked: hand-off defaults.
- Help & feedback: a form inside the app that sends the message to the backend. (The recommendation was an email draft.)
- Not asked, default used: privacy policy and terms are pages on remnas.app, opened in the browser.

### Answers during the step 1 plan

- Only scans with a result count.
- The week starts on Monday 00:00 UTC.
- Onboarding samples are free.
- Change to the plan (reported, not confirmed): the server cannot know a sample by SHA-256, because the app draws it with the date of the day. The app sends `"sample": true`. The first 2 sample scans of an account are free (`SAMPLE_SCAN_LIMIT`).

## Cost numbers (estimates)

- About $0.003 per scan was the first estimate (the backend logs no token counts).
- Measured on 2026-10-14 with 7 synthetic screenshots: about 2,650 input and 260 output tokens per AI call. That is about $0.001 (gemini-3.1-flash-lite) to $0.0015 (gemini-3.5-flash-lite) per scan. Real phone screenshots can need more input tokens.
- 30 scans per week is at most about 130 per month, which is $0.39.
- After the 15% Google fee, a monthly subscriber leaves about $3.85 and a yearly one about $1.73 per month.

## Step 1 (screens and scan limit)

- Plan approved by the user (plan file `dazzling-painting-harbor.md`).
- Built on branch `feature/subscription` (from `feature/notes`). Committed on the user's word ("pls commit first"): 4 commits, not pushed by the assistant.
- Not built in step 1: Google Play Billing and the purchase check. The legal pages were drafts with `[TO DECIDE]` markers and `noindex`.
- The migration `20261014090000_subscription_scan_limit` was not applied to the shared dev database `remna_nestjs`. It was tested on a temporary database that was then dropped.

## Step 2 (Play Billing and staging, decided 2026-10-14)

- Plan approved the same day. Branch `feature/play-billing` from `feature/subscription`.
- The user has a Play Console account and the app `com.dong.remnas`. They upload the build to a Play test track themselves.
- Staging: `staging.remnas.app` (the domain remnas.app is at Cloudflare) on the EC2 server, with pm2 for Node, Caddy for HTTPS, and PostgreSQL and Redis from the compose file.
  - This ends the "staging is postponed" state of 2026-10-12 (see `backend-hosting.md`).
- The user runs every server command. The assistant writes the files and the runbooks (`nestjs-backend/docs/staging-runbook.md`, `nestjs-backend/docs/play-billing-setup.md`).
- Renewals and cancels: Google notifications through Pub/Sub pull, plus an hourly check for rows past their end time (an addition in the approved plan).
- Email on staging and production: Resend (picked from options).
- Approved with the plan:
  - Product `remnas_pro` with base plans `monthly` and `yearly` and offer `trial-7d`.
  - R8 off (R8 was turned on later, see `status-history.md`).
  - `NODE_ENV=production` on staging.
  - The server acknowledges purchases.
  - `obfuscatedAccountId` = user id.
- Play release infrastructure and backend deployment are in scope now. "Do not deploy hosted infrastructure without explicit approval" stays.
- State at the end of 2026-10-14: built and committed on `feature/play-billing` (4 commits, not pushed). billing-ktx 9.1.0 works with Kotlin 2.2.10. The migration `20261015090000_play_subscription` was not applied to the shared dev database.
- 2026-10-14, first upload: the Play Console app had the package `com.dong.remna`, and Play refused the bundle of `com.dong.remnas`. The user created a new Play app `com.dong.remnas` (no code change). The old `com.dong.remna` app stays unused.

## Paywall redesign (2026-10-28)

- The user called the old paywall ugly and too empty.
- Three rendered options were shown as a local HTML file (`~/Desktop/remnas-paywall-options.html`).
- Chosen: C, then the variant "C2". Full cobalt page, centred title + benefits, ink bottom panel with plans + lime button, Peek peeking over the panel.
- Commit 9ec738d on branch `feature/paywall-redesign` (from main), pushed, PR #14.
- The options HTML was deleted after the build.

## Status

- 2026-11-27: the user says billing and the subscription purchase were already tested by them. Do not list "real purchase test" as an open owner action.

## Notes

- Ask before changing the Pro limit.
- A paid Gemini key is required before real users (see `ai-provider.md`).
- The AI call limit was planned to come with the subscription (see `category-expansion.md`).
- Check `git log` and root `PLAN.md` for the build state.
