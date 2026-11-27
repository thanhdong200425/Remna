# Tester feedback (Testers Community report, November 2026)

- Decided: 2026-11-10

## Decisions

On 2026-11-10 the user shared a Testers Community PDF report and asked which items to do.

### Built and merged into `main`, shipped in 7.0 (versionCode 7)

- #4 The scan bar fills by scans left. A warning look at 0 left (option A of rendered options).
- #3 "Nothing to save" screen: the row "No scan used. N of M scans left this week." (option B).
- #6 Sign out asks first, with a non-red confirm (option A, short text). `RemnaConfirmDialog` was added.
- #5 Privacy policy and Terms open in a Custom Tab (`androidx.browser` 1.10.0, approved by the user).

### Rejected

- #2 Exit confirmation on Home back press. Reason: wrong, it is standard Android and breaks predictive back.
- #1 Dark mode. Reason: out of scope. Revisit after launch only if real users ask.
- Page-8 extras (feedback, tutorial, privacy) already exist.

### Still open

- #7 ASO. The user should compare the Play Console description with `~/Desktop/Remnas Play Store/listing-en-US.txt`. Keyword research just before the public launch.

## Status

- 7.0 was uploaded to closed testing on 2026-11-10 and waited for Google review. The next upload needs versionCode 8 (vc8 was built on 2026-11-17, see `crashlytics.md`).

## Notes

- Why: the report mixes real issues with generic advice. This records what was checked so the same items are not argued again.
- For a new tester report, compare with this list first.
- `bundletool validate` was not run for 7.0: downloading and running `bundletool-all.jar` from GitHub was blocked in auto mode. The cached Gradle bundletool jar is not runnable alone. Check the release manifest in `app/build/intermediates/bundle_manifest/release/` instead.
