# Analytics findings (GA4 funnel and Play Console traffic)

- Decided: 2026-11-22 (GA4 funnel), 2026-11-25 (Play Console read)
- Tracking plan: `android/docs/firebase-analytics.md`.

## GA4 funnel "Funnel - new users" (built by the user, 2026-11-22)

- Closed funnel, from 2026-11-17 (to skip the 12 testers):
  - `first_open`, then `onboarding_milestone`, then `login` OR `sign_up`, then `screenshot_selected`, then `analysis_completed`, then `item_saved`.
- The task text said `analyze_success` / `export_done`. The real events are `analysis_completed` / `item_saved`. No code change was needed.
- First data (2026-11-22): 12, 9, 4, 3, 2, 1. The biggest drop is at Sign in (9 to 4). Too few users to conclude.
- The first try showed 0 at the Sign in step because the user used AND (Add condition) instead of OR.
- Test Lab: the app did not skip Analytics on Firebase Test Lab (`firebase.test.lab`), so Play pre-launch robots likely count as `first_open` and drop at Sign in.
  - Fixed in PR #24 (merged 2026-11-25, first release vc10): Analytics is off in the manifest, and on at start except on Test Lab.
- Custom dimensions Kind, Milestone and Source (event scope) exist in property `remnas` since 2026-11-22 (checked 2026-11-25). They are not retroactive.

### Notes

- Why: the next funnel review should use clean data and the same step definitions.
- Before reading funnel numbers, check whether the Test Lab exclusion shipped (vc10). Filter `source=sample` for real use.

## Play Console traffic (read 2026-11-25, last 28 days to about 2026-11-23)

- Impressions 6.97K: 6.96K from "Google Play explore", 11 "Paid and direct", no Google Play search at all. Explore started on 2026-11-17 (the 8.0 production release).
- Impressions by country: India 1.49K, Bangladesh 522, Pakistan 474, Ethiopia 275.
- Acquisitions 11: explore 7, paid/direct 1, not attributed 3. Countries: Indonesia 2, Papua New Guinea 2, Australia 1, Bangladesh 1, Saudi Arabia (the rest).
- Store listing: 51 visitors, 11 install clicks (22%). Default listing: 47 visitors, 12.8% conversion. No experiment.
- Repo check the same day: Test Lab exclusion and signed-out demo were not built yet (no code, no branch). Both were built later on 2026-11-25 (PR #24).

### Ads advice (2026-11-24 and 2026-11-25)

- Ads are not profitable now (cost per install is above the value per install).
- Use a Google App Campaign only to buy about 40 users for the 3-week test: max about $100, tier-1 English countries, only after the demo build is live.
- The 3-week plan lists paid ads as out of scope. The user had not decided to change it. On 2026-11-27 the user chose not to run Google Ads (see `three-week-test.md`).

### Notes

- Explore traffic from low-income countries will not pay $4.99. Do not read impression growth as demand.

## Funnel read on 2026-11-27 (28 days to 2026-11-25)

- 8.18K impressions, then about 51 listing visitors (0.62%), then 11 installs, then 5 first opens, then 2 retained at 7 days.
- Listing conversion (about 13% to 22%) is not the main leak. Traffic is low and wrong (Explore, India / Bangladesh / Pakistan / Ethiopia).
