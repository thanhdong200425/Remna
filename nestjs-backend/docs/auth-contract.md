# Auth contract

- Status: approved 2026-09-23. Rollout steps 1 to 3 are implemented: backend auth in `src/auth/`,
  the Android client, and ownership of product data.
- Covers the API and the rules the Android client must follow. Screen design is not part of it.
- The database shape lives in `prisma/schema.prisma` (`User`, `Session`, and `userId` on
  `Screenshot`, `Analysis` and `Item`).

## Decisions

| Question                        | Decision                                                            | Why                                                                                         |
| ------------------------------- | ------------------------------------------------------------------- | ------------------------------------------------------------------------------------------- |
| Login methods                   | Email + password (main), email code, Google                         | Every email code costs one email.                                                           |
| Email flow                      | Email first; the server says which screen comes next                | The user does not choose "Log in" or "Sign up".                                             |
| Account enumeration             | Accepted; limited by rate limits                                    | The real risk is credential stuffing. Login limits and the breached-password check stop it. |
| Email verification              | Required at sign up, with a 6-digit code                            | The account holds a paid plan and synced data.                                              |
| Password                        | 8–128 characters, no composition rules, not breached, not the email | Product choice. NIST SP 800-63B-4 asks for 15 when the password is the only factor.         |
| Session length                  | Logged out after 60 days without use                                |                                                                                             |
| Same email on password + Google | Linked automatically                                                | Every account has a verified email.                                                         |
| Redis                           | Only short-lived data. Users and sessions stay in PostgreSQL        | Losing Redis data only means asking for a new code.                                         |

Out of scope: the purchase of a paid plan (the plan and its scan limit are in `CLAUDE.md`, "Plan,
scan limit and feedback"), change password or email while logged in, "log out of all devices", MFA,
Apple sign-in, web clients, the email provider choice, the web page for account deletion requests,
hosted deployment.

## Flows

```
Welcome → email → POST /auth/email/check
  next = "password" → Enter password  → POST /auth/login
                      "Email me a code instead" → POST /auth/code {login} → POST /auth/code/login
                      "Forgot password" → POST /auth/code {password_reset} → POST /auth/password/reset
  next = "google"   → "This email uses Google" (Google, or "Email me a code instead")
  next = "signup"   → Create password → POST /auth/signup → Enter code → POST /auth/signup/verify
Continue with Google → Credential Manager ID token → POST /auth/google
```

- Sign up: the `User` row is created only after the correct code. Until then the sign-up waits in Redis
  for 30 minutes. Why: nobody can hold an unverified account on another person's email.
- Resend a sign-up code: call `POST /auth/signup` again with the same body.
- Reset password: the app keeps the code and sends it with `newPassword` in one request. On
  `INVALID_CODE` it goes back to the code screen.

## Endpoints

- All paths start with `/api`. Bodies are JSON.
- Every `/auth/*` request sends the `X-Remna-Device-Id` header: a UUID the app creates once. It is
  only a rate-limit key.
- Emails are trimmed and lowercased. Dots and `+tags` are kept.
- Errors use the product envelope `{ code, message, fieldErrors? }`.
- `language` is `"en"` or `"vi"`: the language of the code email. Without it the email is in
  English. Another value answers `400 INVALID_AUTH_REQUEST`. No column stores it.

| Endpoint                    | Body                                                         | Success                                            |
| --------------------------- | ------------------------------------------------------------ | -------------------------------------------------- |
| `POST /auth/email/check`    | `email`                                                      | `200 { next: "password" \| "google" \| "signup" }` |
| `POST /auth/signup`         | `email`, `password`, `language?`                             | `202 { resendAfterSeconds: 60 }`                   |
| `POST /auth/signup/verify`  | `email`, `code`                                              | `201` session                                      |
| `POST /auth/login`          | `email`, `password`                                          | `200` session                                      |
| `POST /auth/code`           | `email`, `purpose: "login" \| "password_reset"`, `language?` | `202 { resendAfterSeconds: 60 }`                   |
| `POST /auth/code/login`     | `email`, `code`                                              | `200` session                                      |
| `POST /auth/password/reset` | `email`, `code`, `newPassword`                               | `200` session; every older session is revoked      |
| `POST /auth/google`         | `idToken`                                                    | `200` session + `isNewUser`                        |
| `POST /auth/refresh`        | `refreshToken`                                               | `200` session                                      |
| `POST /auth/logout`         | `refreshToken`                                               | `204`, also for an unknown token (idempotent)      |
| `GET /me`                   | Bearer access token                                          | `200` user                                         |
| `PATCH /me`                 | Bearer access token; `displayName`                           | `200` user                                         |
| `DELETE /me`                | Bearer access token                                          | `204`                                              |

Session body:

```json
{
  "accessToken": "…",
  "accessTokenExpiresIn": 900,
  "refreshToken": "…",
  "refreshTokenExpiresIn": 5184000,
  "user": {
    "id": "…",
    "email": "an@example.com",
    "hasPassword": true,
    "hasGoogle": false,
    "displayName": null
  }
}
```

Rules that are easy to get wrong:

- `login`: unknown email, Google-only account and wrong password all answer `INVALID_CREDENTIALS`,
  after the same argon2 work, so the answer and its timing do not show which case it was.
- `code`: answers `202` whether or not the email has an account. It sends nothing for an unknown email.
- `google`: the token must have `aud = GOOGLE_OAUTH_WEB_CLIENT_ID` and `email_verified = true`. Find
  the user by Google `sub`, else link the user with the same email, else create one. An email that is
  already linked to another Google account answers `EMAIL_TAKEN`.
- `PATCH /me`: `displayName` is trimmed and has 1 to 50 characters; `null` removes it. Every other
  value answers `INVALID_DISPLAY_NAME` with `fieldErrors.displayName`. The same body gives the same
  account (idempotent). `displayName` is `null` until the user sets one; Google sign-in does not
  fill it.
- `DELETE /me`: the app confirms first. It deletes the user, the sessions and the Redis keys of the
  email. Events in the user's Android calendar stay. Product data follows in the ownership step.

## Tokens and sessions

- Access token: JWT, HS256, 15 minutes. Claims `sub` (user id), `sid` (session family),
  `iss = "remna-api"`, `aud = "remna-android"`.
  - The server checks it without reading the database. Trade-off: after logout, an access token still
    works for at most 15 minutes.
- Refresh token: 32 random bytes (base64url). The database stores only its SHA-256.
- One `Session` row per refresh token. The rows of one login share `familyId`.
- Refresh rotates the token and moves `expiresAt` 60 days forward.
- Reuse detection: an old (revoked) refresh token revokes the whole family.
  - The rotation updates the row only while `revokedAt` is empty, so of two parallel refreshes with
    the same token only one wins. The other one counts as reuse.
- Password reset revokes every session of the user.
- An hourly cleanup deletes rows after their `expiresAt`.

Android client rules:

- Store the refresh token encrypted with an Android Keystore key. This changes the DataStore rule in
  `android/CLAUDE.md`.
- Run only one refresh at a time (single-flight). Two parallel refreshes revoke the session.
- `401 UNAUTHENTICATED` → refresh once, retry once. `401 INVALID_REFRESH_TOKEN` → delete the tokens,
  show Welcome.
- After a password sign-up or login, save the password with Credential Manager
  `CreatePasswordRequest`, because email and password are on different screens.
- Google: `GetSignInWithGoogleOption` or `GetGoogleIdOption` with
  `serverClientId = GOOGLE_OAUTH_WEB_CLIENT_ID`. The web client ID is public.

## Rate limits

- `rate-limiter-flexible` on Redis. Limits are checked before argon2, the breached-password check and
  sending an email. The numbers are starting values.
- IP limits are loose because mobile users share IPs (CGNAT). Email and device limits are strict.

| Rule            | Routes                                          | Key       | Limit                                    |
| --------------- | ----------------------------------------------- | --------- | ---------------------------------------- |
| `check-device`  | `email/check`                                   | device id | 10 / minute                              |
| `check-ip`      | `email/check`                                   | IP        | 30 / minute                              |
| `login-email`   | `login`                                         | email     | 5 failures / 15 min, then blocked 15 min |
| `login-ip`      | `login`                                         | IP        | 20 / minute                              |
| `send-cooldown` | `signup`, `code`                                | email     | 1 / 60 s                                 |
| `send-email`    | `signup`, `code`                                | email     | 5 / hour                                 |
| `send-ip`       | `signup`, `code`                                | IP        | 20 / hour                                |
| `send-daily`    | `signup`, `code`                                | global    | `EMAIL_DAILY_CAP` sent emails / UTC day  |
| `code-tries`    | `signup/verify`, `code/login`, `password/reset` | one code  | 5 wrong tries, then the code is deleted  |
| `code-ip`       | `signup/verify`, `code/login`, `password/reset` | IP        | 30 / minute                              |
| `google-ip`     | `google`                                        | IP        | 20 / minute                              |
| `refresh-ip`    | `refresh`, `logout`                             | IP        | 60 / minute                              |

- On `signup`, the email limits count only after the password and the email pass, so a user who fixes
  a weak password is not told to wait.
- A successful login or password reset clears `login-email`. Known trade-off: 5 wrong tries block the
  real user's password login for 15 minutes; Google and email codes still work.
- Over a limit → `429 RATE_LIMITED` + `Retry-After`. Daily cap → `503 EMAIL_LIMIT_REACHED` +
  `Retry-After` until the next UTC day.
- Redis down → `503 AUTH_UNAVAILABLE` (fail closed). Only `logout` still works, without its limit.
- Redis keys hold an HMAC of the email, never the plain email: `rl:{rule}:{key}`,
  `otp:{purpose}:{emailKey}` (10 minutes), `signup:{emailKey}` (30 minutes).

## Codes and passwords

- Codes: 6 digits from `crypto.randomInt`, valid 10 minutes, one use, only the newest works, only for
  its own purpose. Redis stores an HMAC of the code (`AUTH_HMAC_SECRET`).
- Passwords: NFKC-normalized, then checked. Hash: argon2id, 19 MiB, 2 iterations, parallelism 1.
- Breached check: Have I Been Pwned range API with k-anonymity (only 5 hex characters of the SHA-1
  leave the server). On timeout (2 s) or error, the password is allowed.

| `WEAK_PASSWORD` rule | Message in `fieldErrors.password` (or `newPassword`)               |
| -------------------- | ------------------------------------------------------------------ |
| Too short            | `Use at least 8 characters.`                                       |
| Too long             | `Use at most 128 characters.`                                      |
| Same as the email    | `Your password can't be your email.`                               |
| Breached             | `This password appeared in a data breach. Choose a different one.` |

## Error codes

| Code                    | HTTP | When                                                                          |
| ----------------------- | ---- | ----------------------------------------------------------------------------- |
| `INVALID_AUTH_REQUEST`  | 400  | A field or the device id header is missing or invalid (`fieldErrors`).        |
| `WEAK_PASSWORD`         | 400  | The password fails a rule.                                                    |
| `INVALID_DISPLAY_NAME`  | 400  | `PATCH /me`: the name is empty, longer than 50 characters, or not text.       |
| `INVALID_CODE`          | 400  | The code is wrong, expired, used, deleted, or has no user or pending sign-up. |
| `INVALID_CREDENTIALS`   | 401  | Wrong email or password, or the account has no password.                      |
| `GOOGLE_TOKEN_INVALID`  | 401  | The Google ID token fails a check.                                            |
| `UNAUTHENTICATED`       | 401  | The access token is missing, invalid or expired, or the user is gone.         |
| `INVALID_REFRESH_TOKEN` | 401  | The refresh token is unknown, expired, revoked or reused.                     |
| `EMAIL_TAKEN`           | 409  | The email has an account, or is linked to another Google account.             |
| `RATE_LIMITED`          | 429  | A rate limit is reached (`Retry-After`).                                      |
| `EMAIL_LIMIT_REACHED`   | 503  | The daily email cap is reached (`Retry-After`).                               |
| `AUTH_UNAVAILABLE`      | 503  | Redis is down, Google sign-in is not configured, or sending the email failed. |

## Ownership of product data (rollout step 3)

Implemented. Migration `20261010170000_product_data_owner`.

- `AccessTokenGuard` is on every `analyses` and `items` route. Without a valid access token they
  answer `401 UNAUTHENTICATED`. `LocalProductApiGuard` and `ENABLE_UNAUTHENTICATED_PRODUCT_API` are
  deleted. No setting opens these routes.
- `Analysis`, `Screenshot` and `Item` have a required `userId`. Deleting the user deletes the rows
  (`ON DELETE CASCADE`).
- The migration deletes every product row from before it. Those rows had no owner. It cannot delete
  files: delete the old files in `SCREENSHOT_STORAGE_PATH` by hand.
- Unique keys are per user: `(userId, sha256)`, `(userId, idempotencyKey)`,
  `(userId, kind, externalId)`.
  - Why: before this, `findDuplicate` searched all rows, so user B could receive user A's item as
    `existing_item`.
- Every read and delete for a request has `userId` in its `where` (`analysis.repository.ts`). Do not
  load a row by `id` alone and check the owner after.
- Another user's draft or item answers the same `404` as a missing one. A `403` would show that it
  exists.
- The screenshot route needs both the owner's access token and `x-remna-screenshot-token`.
- `DELETE /me` also deletes the user's product rows, scan counts, feedback messages and screenshot
  files. Rows first, files second.
  If the process stops between the two, files with no row stay on disk; nothing can read them
  through the API. A cleanup job for such files does not exist yet.
- The draft cleanup job runs for all users. It has no request and no user.

## Environment

| Name                           | Rule                                                                         |
| ------------------------------ | ---------------------------------------------------------------------------- |
| `REDIS_URL`                    | required; `redis://` or `rediss://`                                          |
| `JWT_ACCESS_SECRET`            | required; at least 32 characters                                             |
| `AUTH_HMAC_SECRET`             | required; at least 32 characters; different from `JWT_ACCESS_SECRET`         |
| `GOOGLE_OAUTH_WEB_CLIENT_ID`   | required in production; without it `POST /auth/google` answers 503           |
| `EMAIL_TRANSPORT`              | `console` (prints codes to the log; production rejects it) or `resend`       |
| `RESEND_API_KEY`, `EMAIL_FROM` | required with `resend`                                                       |
| `TRUST_PROXY`                  | `loopback` behind Caddy on the same server, so rate limits see the user's IP |
| `EMAIL_DAILY_CAP`              | default 90, below the Resend free tier of 100 emails per day                 |

- None of these go into the Android app.
- Production needs `EMAIL_TRANSPORT=resend`. The `console` transport prints codes to the log, so
  production refuses it on purpose.
- Manual setup: in Google Cloud, create an OAuth **Web** client (its ID is
  `GOOGLE_OAUTH_WEB_CLIENT_ID`) and an **Android** client (package name + SHA-1 of the signing key).
- Never log passwords, codes, tokens, ID tokens or password hashes. Log the user id, not the email.
  The one exception is the `console` transport, for local development.

## Rollout

1. **Backend auth** — done: `User`, `Session`, Redis, `/auth/*`, `/me`.
2. **Android auth** — done: screens, token storage, refresh.
3. **Ownership** — done: the section above, together with the Android change that sends the access
   token and shows Sign in as the first screen.
4. Done: "authentication" is removed from the out-of-scope lines in `CLAUDE.md`.

## Open questions

- A Google ID token `nonce` against replay.
- Should `DELETE /me` require a recent login?
- `externalId` (the Android event id) comes from one device. Should its unique key also include
  the device? Today it is unique per user and kind.
- Email provider: Resend (decided 2026-10-14).
- The web page for account deletion requests (Google Play requires it before release).

## References

- [OWASP Authentication Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html)
- [OWASP Password Storage Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html)
- [NIST SP 800-63B-4](https://pages.nist.gov/800-63-4/sp800-63b.html)
- [Have I Been Pwned: Pwned Passwords API](https://haveibeenpwned.com/API/v3#PwnedPasswords)
- [Android: Sign in with Google via Credential Manager](https://developer.android.com/identity/sign-in/credential-manager-siwg)
- [Google Play: account deletion requirements](https://support.google.com/googleplay/android-developer/answer/13327111)
