# 3-week go/no-go test (2026-11-25 to 2026-12-15)

- Decided: 2026-11-24, updated 2026-11-25, 2026-11-27 and 2026-11-28
- Plan file in the main checkout (untracked on 2026-11-27): `marketing/3-week-test-plan.md` (written 2026-11-24). Other drafts: `marketing/launch-plan.md`, `marketing/launch-platforms-2026-11-27.md`.

## Decision (2026-11-24)

- Goal: earn money from the app. Numbers were weak, so the user chose one last 3-week test before stopping Remnas.
- Activation fix: a signed-out sample demo with a hand-written result (no backend call). Sign in only for the user's own screenshot.
  - Built with the Test Lab exclusion on 2026-11-25, PR #24 (`feature/signed-out-demo`). The user checked a device video. Merged 2026-11-25.
  - vc10 AAB (R8 on for the first time) was built the same day in `~/Desktop/Remnas vc10`.
  - The user uploaded it to production and sent it for Google review on 2026-11-25. The R8 release APK was tested on an emulator first: scan, save, demo, Google sign-in, no crash.
  - Next upload is vc11.
  - GA4 custom dimensions already existed (2026-11-22).
- Channels chosen: ASO + Store Listing Experiment, Product Hunt + Show HN, user interviews. Not Reddit or Quora.
  - User interviews were dropped on 2026-11-28 (see the 2026-11-28 update).
- Entertainment videos (What if, A/B series) stopped: about 2,000 views gave 0 traced installs (see `marketing-videos.md`).
- Kill criteria (the user's choice): at least 20% of new users save a real item (`saved_own_item`) AND at least 1 trial or Pro purchase.
  - Added by the assistant: at least 40 new real users. Changed to at least 20 on 2026-11-28 (see the 2026-11-28 update).
  - Miss any criterion and the project stops for good.
- Decision day: 2026-12-15. Move it later if the new build is live after 2026-12-03.

## 2026-11-25 updates

- Paid ads: advice was a Google App Campaign only after the demo is live, max about $100, tier-1 countries, to buy test users (see `analytics-findings.md`).
- The user postponed the ASO / Store listing experiment and the rest of the open channel work until after 2026-12-15.
  - Until then only vc10 is live as the change under test.
  - New users come mostly from Play Explore (India, Bangladesh, Pakistan, Ethiopia).

## 2026-11-27 update (the user reversed part of the 2026-11-25 postponement)

- Funnel read (28 days to 11-25): 8.18K impressions, about 51 listing visitors (0.62%), 11 installs, 5 first opens, 2 retained at 7 days.
  - Listing conversion (about 13% to 22%) is not the main leak. Traffic is low and wrong (Explore, India / Bangladesh / Pakistan / Ethiopia).
  - At this rate the test reaches only about 4 to 7 first opens by 12-15. The 40-user criterion will fail without new channels. (Changed to 20 users on 2026-11-28.)
- The public listing says "Updated Nov 25" with the demo in "What's new", so vc10 looks live. Test start = 11-25.
- The user chose now:
  - Free outreach with a UTM Play link (`utm_source=outreach`). Replaced on 2026-11-28: no group or 1:1 outreach.
  - Edit the title, the short description and the screenshot order (03-event first).
  - Fix Data safety. The public page says "No data collected", which does not match the app.
- Not chosen: Google Ads. Store Listing Experiment: not worth it at about 50 visitors per month.
- Todoist plan (Side projects, section Remnas, replaced on 2026-11-28 for R2 and R3): R1 (27/11, Data safety + listing), R2 (28/11, outreach prep + first 10 people), R3 (29/11, next 10 + 2 groups), a weekly check on Mondays from 30/11 to 14/12, R4 decision day 15/12.
- Drafts written by subagents: `marketing/data-safety-draft-2026-11-27.md`, `marketing/play-listing-draft-2026-11-27.md` (untracked).

## 2026-11-28 update (the user dropped group and 1:1 outreach)

- Dropped:
  - Posts in Facebook and Zalo groups.
  - 1:1 messages: DMs to friends, follow-up DMs, and user interviews by message.
  - Tinhte (it needed a message to a moderator).
  - The `utm_source=outreach` plan and the outreach kit. The kit is archived in `marketing/_archive/outreach-kit-2026-11.md`.
- Channels kept:
  - Short video (TikTok, YouTube Shorts).
  - Product Hunt (3/12) and Show HN (9/12).
  - Indie Hackers "Show IH".
  - Launch directories: SaaSHub, AlternativeTo, TinyLaunch, Microlaunch, StartupBase, Fazier, Launching Next, BetaPage, Uneed, Peerlist.
- Still excluded: Reddit and Quora (decided 2026-11-24).
- Decision-day target (2026-12-15) changed from at least 40 users to at least 20 users.
  - Other criteria stay: at least 20% `saved_own_item`, and at least 1 trial or Pro purchase.
- Why:
  - The user does not want to do group or 1:1 outreach now.
  - With fewer channels, 40 users is not realistic. The 2026-11-27 funnel read gives about 4 to 7 users at the current rate.
- Todoist (2026-11-28): R2 is now "Review PR privacy + xem Crashlytics". R4 and the weekly check use the 20-user target. R3 (outreach) and the R2 contact-list leaf must be deleted by hand.

## 2026-12-03 update (vc11 ships in the middle of the test)

- vc11 adds the acquisition question ("Where did you hear about Remnas?") and the Google Play In-App Review. The icon stays the same (the user chose this on 2026-12-03).
- Target upload: 05/12 to 06/12, before Show HN on 09/12.
- vc11 changes the app during the test. So the numbers before and after it are not the same app.
- On 2026-12-15, split the numbers before and after the vc11 live date.
- Watch the rate from `intro_seen` to `sample_tried` before and after vc11. The new step may lower it.
- The new `acquisition_answer` event (param `channel`) shows where new users come from. GA4 needs the custom dimension `channel`: see `android/docs/firebase-analytics.md`.
- See `onboarding.md` (2026-12-03 update).

## 2026-12-08 result (test ended early, Remnas stopped)

- Numbers read on 2026-12-08 in GA4 and Play Console (25/11 to 07/12). Details: the "Số tuần" table in `marketing/3-week-test-plan.md`.
  - 12 `first_open` in GA4. 5 are not real users: 4 OnePlus 8 (`IN2025`) with no country and no onboarding (probably Google's pre-launch test devices), and 1 user in VN (probably the owner's test device).
  - About 7 real users (GB, ID, IN, LK, US, DE, PT). All 7 uninstalled the app.
  - Real `saved_own_item`: 0 of 7. The only `saved_own_item` came from the VN test device.
  - Trial or Pro: 0. The newest Remnas order in Play Console is from 30/10 (a test order).
  - Product Hunt (03/12): 0 users from `utm_source=producthunt`.
  - vc11 went live on 03/12. 2 `acquisition_answer` events, both `channel=play_store`.
- All 3 kill criteria fail (at least 20 real users, at least 20% `saved_own_item`, at least 1 trial or Pro).
- The user's decisions on 2026-12-08:
  - Drop Show HN (09/12). Why: even with Show HN, the criteria are very unlikely to pass.
  - End the test now, 7 days before 15/12.
  - Stop Remnas for good. Not chosen: keep it as an AI Engineer portfolio project, or run a new test (for example fix activation first).
  - Put the time into Lexio and a new idea that can earn money.
- Todoist: R7 (Show HN), R8b (day-14 title check) and the weekly "Xem số tuần" task are deleted. R4 (decision day) stays for the user to tick.
- Todoist (later on 2026-12-08): the task "Shorts quảng bá Remnas" is deleted too.
- What "stopped" means (the user chose this on 2026-12-08):
  - No more Remnas work: no features, no videos, no marketing.
  - The app stays published on Google Play. `remnas_pro` stays on sale.
  - `remnas-api` keeps running, and user data stays on the server.
  - The landing page `remnas.app` (with /privacy and /terms) stays as it is.
  - Nothing is cancelled: no AI key, Cloudflare, Firebase, Google Cloud or ElevenLabs change.
  - This holds until the end of December 2026. The user decides the next step then (for example unpublish, turn off `remnas-api`, delete user data).
- Shared with Lexio, so never remove these with Remnas:
  - The EC2 server: `lexio-api` runs next to `remnas-api` (`nestjs-backend/docs/staging-runbook.md`, Caddyfile import of `/etc/caddy/lexio*.caddy`).
  - The domain `remnas.app` and its Cloudflare zone: Lexio's API, privacy, terms and delete-account pages are on `lexio-api.remnas.app`.
- Still true while the app is live:
  - Privacy promises stay: in-app account deletion, and email deletion requests to `contact@remnas.app` within 30 days.
  - Each scan still costs a little AI money (about $0.001 with Claude Haiku).

## Notes

- Why: the user wants a clear stop/go answer, not more open-ended work.
- Since 2026-12-08, Remnas is stopped. Do not suggest new Remnas features, videos or marketing.
- Lesson for the next idea: Remnas built the app, backend and billing first and looked for users later. For a new idea, answer "who is the user" and "who pays, how much" first, and test demand cheaply before writing app code.
- Related: `analytics-findings.md`, `onboarding.md`.
