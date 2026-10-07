# Waitlist sheet (Google Apps Script)

The landing page sends each waitlist email to a Google Sheet through a small Apps Script web app.
`Code.gs` in this folder is the script. Google hosts it, so this folder is not part of the Vite build.

## What the sheet stores

| Column       | Value                                             |
| ------------ | ------------------------------------------------- |
| Signed up at | Date and time of the first sign-up                |
| Email        | Lower-case email                                  |
| Page version | `general` or `parents` (from `?v=` in the page URL) |

- One email gets one row. A second sign-up with the same email changes nothing.
- The email addresses are personal data. Keep the sheet private. Do not share it by link.

## Setup

1. Create a new Google Sheet. Name it, for example, `Remnas waitlist`.
2. Open **Extensions > Apps Script**.
3. Delete the example code. Paste all of `Code.gs`. Save.
4. Click **Deploy > New deployment**. Choose the type **Web app**.
5. Set **Execute as** to **Me**. Set **Who has access** to **Anyone**.
6. Click **Deploy** and approve the permission request. The script needs access to this sheet.
7. Copy the **Web app URL**. It ends with `/exec`.
8. Paste the URL into `waitlistEndpoint` in `landing/src/waitlist.ts`.

The script creates the `Waitlist` tab and the header row on the first request.

## Test the script

Replace `URL` with the web app URL.

```sh
curl -L -H "Content-Type: text/plain" \
  -d '{"email":"test@example.com","variant":"general"}' "URL"
```

- Expected answer: `{"ok":true}` and one new row in the sheet.
- Run it again. Expected: `{"ok":true}` and no second row.
- Send `"variant":"other"`. Expected: `{"ok":false,"error":"invalid"}` and no new row.
- Then test the real form with `yarn dev:landing`, and delete the test rows.

## Change the script later

- Google keeps running the old code after you save.
- To publish a change: **Deploy > Manage deployments > Edit > Version: New version > Deploy**.
- This keeps the same URL. **New deployment** creates a different URL.

## Limits

- The URL is public. Anyone can send requests to it, so spam rows are possible.
- The script only accepts a valid email and a known page version, and it ignores repeated emails.
- Keep the email rule in `Code.gs` (`isValidEmail`) the same as `isValidWaitlistEmail` in
  `landing/src/waitlist.ts`.
