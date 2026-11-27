# Play Store listing and images

- Decided: 2026-10-13 (images), 2026-11-27 (listing changes)
- Drafts in the main checkout (untracked on 2026-11-27): `marketing/play-listing-draft-2026-11-27.md`, `marketing/data-safety-draft-2026-11-27.md`. Vietnamese listing: `android/docs/play-listing-vi.md`.

## Images (2026-10-13)

- The user asked to redo the Play Store images that another agent had made in `~/Desktop/Remnas Play Store/`.
- Their words about the old set: "they are too ugly except the app icon, and device frame is wrong, it's like tablet".
- Their words about the new set: "I wanna take from real app, but I need something to make it doesn't look like raw screenshot in real app, instead I wanna something that can attract and create a strong impression for users".
- The old set was hand-drawn HTML copies of the app screens (not the real app), a phone frame of 700 x 1280 px, a grey background, and capital-letter labels above each title.

### The new set (the user had not given feedback on it)

- 8 screenshots (1620 x 2880) and a feature graphic (1024 x 500). `icon-512.png` is unchanged. The old files are in `old/`.
- Real app screens inside a drawn phone frame (412 x 915 dp, camera hole, status bar).
- Cobalt background, one lime image, Manrope titles, Peek, the kind stickers, a drawn "screenshot" card next to the phone, and "Goes to <app>".
- Six kinds only. Nothing names the note kind, because it was not built then.
- Source: `~/Desktop/Remnas Play Store/source/` (`shots.js` has one entry per image, `render.sh` makes the PNG files, `README.md` has the steps).
- The capture test `StoreShotsCapture.kt` is in `source/capture/`. It is not in the git repository. The user was asked if they want it there. No answer yet.

### Notes

- For store or marketing images, use real app screens and design around them. Do not draw app screens by hand.
- When the app UI changes, capture again and run `render.sh`.
- Style rules from `landing-page.md` apply: no small capital-letter labels.
- Interpretation, not confirmed: the user accepts the cobalt style. Ask before a large restyle, and show rendered options.
- The Home screen changed after these images were made (see `home-screen.md`).

## Vietnamese listing (2026-11-20)

- See `vietnamese-version.md`. App name "Remnas: Screenshot thành việc" (30 character limit).

## Listing changes chosen on 2026-11-27

- Edit the title, the short description and the screenshot order (03-event first).
- Fix Data safety: the public page says "No data collected", which does not match the app.
- Not chosen: Google Ads. Store Listing Experiment: not worth it at about 50 visitors per month.
- Details in `three-week-test.md`.

## ASO (open)

- From the tester report: compare the Play Console description with `~/Desktop/Remnas Play Store/listing-en-US.txt`. Do keyword research just before the public launch (see `tester-feedback-2026-11.md`).
