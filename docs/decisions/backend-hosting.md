# Backend hosting and deployment

- Decided: 2026-09-23 (Workers deferred), 2026-09-25 (EC2 scope), 2026-10-11 to 2026-10-14 (staging), 2026-11-20 (deploy flow)
- Runbooks in the repo: `nestjs-backend/docs/staging-runbook.md`, `nestjs-backend/docs/play-billing-setup.md`.

## Cloudflare Workers migration deferred (2026-09-23)

- The user deferred the Cloudflare Workers migration of `nestjs-backend/`.
- The `worker/` folder (a migration plan only, no code) was deleted. All mentions in the Android code and `android/PLAN.md` were removed.
- The old plan is still in git history (commit `de6f509`, `worker/PLAN.md`).
- Why: the user wants to focus on validating the product idea and on distribution. Infrastructure changes come later.
- Keep NestJS + PostgreSQL as the backend. Do not plan the Workers migration.
- If hosting comes up again, the earlier trade-offs apply. These need changes before Workers can run the backend: `sharp`, `node:fs` storage, the `setInterval` cleanup, and the POST `/analyses` call that blocks for about 125 s.

## Backend deployment in scope (2026-09-25)

- On 2026-09-25 the user expanded the scope to deploy `nestjs-backend/`. At that time the repo `CLAUDE.md` still listed "backend deployment" as excluded. Lexio's backend was deferred.
- Why: launch the app to EU/US users on AWS credits.
- Chosen setup (the user created it in the AWS console):
  - Region us-east-1, because the target users were EU/US.
  - 1 x t4g.small, Ubuntu 26.04 arm64, 25 GiB encrypted gp3, Elastic IP, IMDSv2 with hop limit 2, CPU credits Standard, termination protection.
  - Access through SSM Session Manager. Port 22 is closed after SSM works.
  - On the host: 2 GB swap, Docker from the official apt repo, then Caddy + remna-api + Postgres + Redis in one compose stack.
- On 2026-09-25 the app was not in production: no public users and no release APK with a production API URL.
  - The Android app only generated a debug LAN URL (`android/app/build.gradle.kts`). So changing the domain then cost almost nothing.

### Domain and HTTPS

- API host chosen on 2026-09-25: `remna-api.studygo.id.vn`, on a domain the user already owned. Other projects follow the same pattern.
- The user knows nginx better but still chose Caddy, because it gets and renews HTTPS certificates by itself.
- Before a public launch, consider a Remnas-owned domain, mainly for email sender reputation.
- Later this became `staging.remnas.app` (see below). The old host `remna-api.studygo.id.vn` does not answer any more.

### Email provider options (researched 2026-09-25)

- SES: the AWS account was in the sandbox (200 per day, 1 per second) on the `ESSENTIALS` pricing plan ($0.16 per 1,000; pay-as-you-go is $0.10 per 1,000).
  - The SES free tier of 3,000 per month ended for new customers on 2026-07-21.
  - The EC2 instance role has only CloudWatchAgentServerPolicy and AmazonSSMManagedInstanceCore, so SES needs an extra `ses:SendEmail` policy.
- Resend: Free = 3,000 per month, 100 per day, hard stop. Pro = $20 per month for 50,000.
  - API rate limit 10 requests per second. No manual review.
  - DNS records go on `send.<domain>`, so the root MX is not touched.
  - Logs and metadata are stored in the US on every plan.
- `EmailSender` in `src/auth/email-sender.ts` is provider-neutral, wired in `auth.module.ts`.

## Staging and email provider (2026-10-11)

- Staging wanted. The user's words: "android => internal testing, backend => staging env that will run in my personal aws + pm2".
  - The Node process runs under pm2, not inside the compose stack. This replaces the "remna-api in one compose stack" part above.
  - Play internal testing means Play release infrastructure (release build type, signing, a release API URL) is wanted. The repo `CLAUDE.md` files still listed it as excluded.
- Code findings of 2026-10-11 (check again before relying on them):
  - `ApiBaseUrl` is generated only for the debug variant.
  - No code sets Express `trust proxy` (auth rate limits use `@Ip()`).
  - `NODE_ENV` allows only development, test and production.
  - `android/local.properties` had no `remna.googleWebClientId`.
- Email provider: the user asked "Resend or AWS" for the first production release, target 100 to 1,000 users.
  - Answers: only account-verification (OTP) emails for now, "may be below 100 emails" per day.
  - Recommendation: Resend Free (3,000 per month, 100 per day), sending from `remnas.app`. Use SES only if the app regularly passes 100 per day.
  - Not confirmed by the user that day. Prices were not re-checked on the official pages. (Resend was picked from options on 2026-10-14, see `subscription.md`.)
- Open items at that time: the email provider (the backend refuses to start with `NODE_ENV=production` while `EMAIL_TRANSPORT` allows only `console`), S3 for screenshots (retention not decided), moving storage off `node:fs`.

## Staging postponed, then started (2026-10-12 to 2026-10-14)

- 2026-10-12: the user said: "I don't wanna push to staging env for now, I wanna implement all the features of the app first before deploying to staging".
  - Do not suggest staging, Play internal testing or other deploy work as a next step while the category steps are open. Root `PLAN.md`, section "Later", records this (see `category-expansion.md`).
- 2026-10-14: staging started again with the subscription step 2 plan: `staging.remnas.app` on the same server, pm2 + Caddy (see `subscription.md`).

## Direct SSH check (2026-10-13)

- The user asked if the assistant can access the server. Port 22 was closed on purpose (access only through SSM).
- The user opened port 22 to all IPs for a short time. A read-only check of the server showed:
  - password login off, keyboard-interactive off, root login by key only,
  - `unattended-upgrades` enabled,
  - 24 GB disk with 21% used, 1.8 GiB RAM,
  - Docker not installed and nothing listening on 80 or 443, so nothing was deployed.
- The user then chose to go back to Session Manager and revoked the rule the same day.
- State since then: port 22 closed, access only with the SSM-based `ssh` alias.

## How a deploy works (2026-11-20)

- The live API host is `https://staging.remnas.app/api/` (Caddy, `deploy/Caddyfile`).
- The app's production traffic uses this server: pm2 `remnas-api`, port 3001, next to `lexio-api`.
- To deploy after a merge into `main`, with the user's approval: run `nestjs-backend/deploy/deploy.sh` on the server.
  - It pulls main, builds, restarts pm2, waits for READY, and writes `.git/remnas-deploy/last-successful-commit`.
- Then check `curl https://staging.remnas.app/api/health/ready` and `pm2 logs remnas-api --lines 40 --nostream`.
- On 2026-11-20 commit `f087c73` (PR #20 + #21, Vietnamese) was deployed this way at the user's request. RAM use on the host was 85.7%.

## Notes

- Treat deploy work as in scope. Do not create AWS resources or deploy without asking.
- Open: S3 for screenshots (retention not decided), moving storage off `node:fs`.
