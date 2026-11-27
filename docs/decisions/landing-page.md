# Landing page (remnas.app)

- Decided: 2026-10-11 (style rules), 2026-11-22 (Play links)
- Hosting and deploy details are not here. The landing page is deployed to Cloudflare Pages from `main` (project `remnas`) and to GitHub Pages. `landing/vite.config.ts` must keep `base: "./"`.

## Style rules (2026-10-11)

- The user looked at the demo box ("Watch how it works") and said (own words): "they are small, ugly in font family and the styles like border radius are bad". They asked for a look that is "not ai-generated style".
- What they disliked (values at that time):
  - Small text: tab names 11px, step names 9px, card text 11px, button 10px.
  - DM Mono in capital letters for small labels.
  - Many corner sizes in one box (full pills, 9, 12, 20, 24, 28px).
- What they picked from three rendered options ("A: text tabs + step line"), and also for the six hero chips:
  - Labels in the text font (DM Sans), normal letters, 13px or more. Main UI text 14–15px.
  - Two corner sizes: 16px for boxes, 10px for buttons and tabs. No pills for tabs or chips.
  - Plain text tabs with a cobalt line under the open one. Steps on one line with small numbered circles.
  - Each fact one time on screen (no repeated "Ready to save", no eyebrow label above the title).
- Why: the first version copied the old page style (tiny mono labels, pills on everything). The user reads that style as machine-made.
- Use these rules for new or changed UI on the landing page. The comment at the top of the demo box rules in `landing/src/landing-page.css` repeats them.
- The same method (rendered options, then a choice) worked on 2026-10-13 for the Android nav bar (colours and width) and on 2026-10-14 for the code email (the user picked "C · Peek holds the code" at once). Options pages are temporary and are deleted after the build.
- Open (interpretation, not confirmed): the other sections (hero eyebrow, "How it works" cards, privacy) still use DM Mono capital labels and large pills. Ask before restyling them.
- The Play Store images follow the same rule: no small capital-letter labels (see `play-store-listing.md`).

## Google Play links and UTM (PR #23, merged and live 2026-11-22)

- The header, hero and final buttons link to Google Play (live on `remnas.app` and `/vi/`).
- UTM rules:
  - Default: `utm_source=landing`, `utm_medium=website`, `utm_campaign=<header|hero|final>_<en|vi>`.
  - `utm_content` is always the button.
  - If the page URL has a valid `utm_source` (for example from a TikTok link), source, medium and campaign are passed on.
- The waitlist form, `waitlist.ts` and `landing/waitlist-sheet/` were deleted on the user's request. The endpoint was never set. No emails were ever saved.
- The FAQ now says the app is on Google Play and has English and Vietnamese.
- Why: the app is in production. The user wants to measure installs per button and per video.

## Notes

- Marketing video links should point to `remnas.app` with `?utm_source=tiktok&utm_medium=video&utm_campaign=<episode>` (or `utm_source=youtube`). Play Console then shows the source.
- Related: `analytics-findings.md`, `marketing-videos.md`.
