# Onboarding

- Decided: 2026-10-10 and 2026-10-11 (direction B)
- The source of truth is `android/PLAN.md`, section "Onboarding". The "Demo before Sign in" change of 2026-11-25 is in the same file (see also `three-week-test.md`).

## Decisions

The user chose the onboarding step by step, from options and from a drawing. Own words: "from now, I choose option B".

- Flow (direction B): 3 intro pages, then Sign in, then sample picker, then demo (Preview to Draft, or Preview to Choose word to Review word), then share guide, then Home with a checklist.
- Order: intro, then Sign in, then the demo with the real AI. The analyze API needs a token, so the demo came after sign-in. (This changed on 2026-11-25: a signed-out demo with a hand-written result now shows before Sign in.)
- Intro look: one full cobalt screen per page, lime button with ink text.
  - The user rejected the two-part layout of the Sign in screen for the intro. Own words: "I wanna the intro take all spaces rather than have the layout like sign in screen".
- Kinds: the intro shows all six kinds and six target apps, also the four kinds that were not built yet ("Six in the intro, two samples", 2026-10-11).
  - The sample picker lists only kinds that work (event, word).
  - The intro then names things the app could not do yet. The user was told and still chose it.
- Kind picker: none.
- Demo header: round button, a bar with one part per step, Skip, a large left title, "Demo · step 1 of 3", one short sentence.
  - Used in the demo only. Normal Preview and Draft keep `RemnaScreenHeader`.
- Word demo: four steps (Preview, Choose word, Review word, share guide). The event demo has three.
- Skip in the demo: discards the sample and opens Home. No Skip on the share guide. The user kept the draft ("Oke I wanna keep it").
- Progress: saved on the device, once per install. Sign out does not reset it. No backend change.
- Plain direction B has no "Open share menu" practice button. Do not add it unless the user asks.

## Build

- The drawing was an artifact. The user asked for it to be deleted after the build, and it was deleted.
- Merged into `main` on 2026-10-11, PR #1, merge commit `925a2ba`.
- Base branch: `feature/onboarding` was fast-forwarded to `authentication-remaining` (commit `8893571`), because the sign-in gate was there and not on `main`.
- Kept from the old onboarding (2026-09-23, commit `0364eb2`, never merged):
  - the two synthetic samples with the landing page example,
  - Save of the event sample creates a real Android event on next week's Saturday,
  - the share guide,
  - the 3-step Home checklist.
  - The build started from a cherry-pick of that commit.

## 2026-12-03 update (vc11): acquisition question and In-App Review

The user chose these:

- Place: after the intro, before the sample demo. New flow: Intro, then the question, then the demo, then Sign in.
- Shape: one answer or Skip.
- Answers: Play Store, TikTok, YouTube, Instagram, Product Hunt, Hacker News, Google search, AI chat, A friend, Other.
- "Other": an optional text field. The text goes to the backend through `POST /feedback` after sign-in (category Other, prefix `[acquisition] `).
- Look: like the intro (cobalt screen, white text, pill chips, Skip at the top right).
- In-App Review: ask Google for the rating popup after the first own saved item, once per device.
- New dependency `com.google.android.play:review-ktx:2.0.2`: approved on 2026-12-03.

My choices (the user can change them):

- The answers are shuffled each time. "Other" is always last. Why: a fixed order favors the first answers.
- A start from the Share Sheet does not see the question. Why: that user goes straight to Sign in.
- A phone that finished the demo before vc11 does not see it. Why: that is an existing user.
- No user property. The answer is only an event parameter.
- The event parameter is `channel`, not `source`. Why: GA4 already has a built-in `source` dimension.
- The typed "Other" text never goes to Analytics. It stays on the device until it is sent.
- Review: the flag is set only when the request succeeds. Sign out does not reset it. A user who saved items before vc11 is asked on the next save.
- Google decides if the popup shows. The app cannot know. Debug builds and apps not installed from Play show no popup.

Details: `android/PLAN.md` ("Acquisition question and In-App Review") and `android/docs/firebase-analytics.md`.

## Not decided

- A paywall step (monthly subscription, no price at that time).
- A word-by-word review of the copy.
- Samples for the four new kinds.

## Notes

- Why: a new user must see what Remnas does before the sign-in wall. The main habit (share a screenshot from another app) happens outside the app, so it needs teaching.
- When a new kind is built, add its sample tile and update the intro copy (`intro_body_2`, `IntroKind`).
- See `category-expansion.md` for the kinds and `positioning-and-target-user.md` for the target user.
