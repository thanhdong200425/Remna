# Category expansion (new scan kinds)

- Decided: 2026-10-10 to 2026-10-13
- The detailed plan and open questions are in the root `PLAN.md`, section "Planned for v2: more categories". Keep `PLAN.md` up to date. It separates decided points, proposals and open questions.

## Decisions of 2026-10-10 (picked from options)

- New kinds, all four chosen: tasks and reminders, contacts, places, notes and links. Calendar and vocabulary already existed.
- Hand-off to the other app: "Mix by category". Use an Android intent where Android supports it well. Use an API only where the intent is not good enough.
- Several actions in one screenshot: "AI picks, user can switch".
  - Remnas shows the best draft at once.
  - Chips show the other detected actions. The user taps one to switch.
- Target user: young people / young working adults (see `positioning-and-target-user.md`).

### Vocabulary export (decided later on 2026-10-10)

- The user wants saved words to go to vocabulary apps like Anki and Quizlet. Own words: "I wanna it can be imported into vocabulary apps like Anki, Quizlet".
- Anki timing: both. A "Save to Anki" switch at confirm time, and a "Send to Anki" action in the library for older words.
- Keep a copy: yes. Remnas keeps the word in its library after sending it. This answers the "save in library" question for vocabulary only.
- Quizlet: a general text export from the library (tab-separated text, copy or share). Quizlet has no public API. It imports only by paste on quizlet.com.
- Recommendation, not confirmed as a decision: use the AnkiDroid API (`com.github.ankidroid:Anki-Android:api-v1.1.0` from JitPack, runtime permission `com.ichi2.anki.permission.READ_WRITE_DATABASE`, `<queries>` entry for `com.ichi2.anki`), not the share intent.
  - This was later changed in the step 2 plan: no library (see "Step 2").

### Library and database (decided later on 2026-10-10)

- New kinds also save an item in the library. Own words: "Oke I thing we should save them". So all 6 kinds keep an item in Remnas.
- Database: one generic `Item` table with a JSON payload. Calendar and vocabulary move into it now (picked "Generic table, move all"). One `/items` API replaces `/calendar-items` and `/vocabulary-items`.
- Approved in the step 1a plan:
  - Columns: `kind`, `analysisId`, `screenshotId`, `payload`, `payloadVersion`, `externalId` (Android event id, later the Anki note id), `createdAt`. No `title` column.
  - Zod validates the payload on every write and read.
  - "Not found" code is `ITEM_NOT_FOUND`.
- Switch to another kind: extract on demand, through `POST /analyses/:id/kind` (approved with the step 1b plan).
- Switch scope: any kind, detected kinds first. A "More" chip opens the other kinds. If the AI finds nothing for the picked kind, Remnas shows a message.

## Step 1a (built 2026-10-10)

- Commit `ad74ae4` on branch `feature/generic-item-table`.
- Not pushed or merged at that time.
- A second Claude session built data ownership on the same day: `userId` on `Screenshot`, `Analysis`, `Item`, and an access token on every product route. Commit `8fb52d0`, on top of `ad74ae4`. Its worktree and branch were removed after that.

## Step 1b (decided and built 2026-10-10)

- Branch `feature/kind-switch`, from `8fb52d0`.
- Picked by the user:
  - A scanning screen replaces the draft during a switch.
  - A dialog asks first, only when the draft was edited ("Ask first").
  - The `HandOff` interface moves to step 2.
  - A small AI test set now: 18 synthetic screenshots, `yarn eval:kinds`.
- Approved with the plan:
  - Each kind costs at most one AI call per screenshot (`Analysis.otherDrafts` keeps drafts and "nothing found").
  - A repeated switch is idempotent (safe to run many times).
  - The app writes `pendingKindSwitch` to disk before the request.
  - Chips are at the top of `Draft` and `ChooseWord`. They are hidden once an Android event exists.
  - `KIND_NOT_FOUND` (422) leaves the draft unchanged.

## Step 2 (decided 2026-10-11, Anki and export)

- Branch `feature/anki-export`, from `3beb9f2`.
- Picked by the user from options:
  - Anki and the text export in one step.
  - Without AnkiDroid, the review screen hides the switch. The word screen explains with an install button.
  - A note type named "Remnas" with 6 fields.
  - The user picks a deck and Remnas remembers it.
  - "Send to Anki" works one word at a time.
  - The export has all saved words.
  - The `HandOff` interface moves to step 3.
  - The AI call race of the switch is fixed first, in its own commit (`3beb9f2`).
- Approved with the plan:
  - `PUT /items/:id/anki-note` (204, vocabulary only) stores the note id in `Item.externalId`.
  - Save first, then send from the word screen.
  - One Anki card per word text.
  - The Anki note stays when the word is deleted in Remnas.
  - Tag `remnas`.
  - Export = word, tab, definition, at most 100,000 characters.
- No AnkiDroid library.
  - Remnas calls the AnkiDroid content provider from its own code (`core/data/anki/ContentProviderAnkiDroid.kt`).
  - Reasons the user approved: the library needs JitPack and a dependency outside the catalogue. Its package file says GPL-3.0.
- Built and merged on 2026-10-11.
- Still open for a later step: "Send all to Anki", a file export for more than about 1,000 words, a limit of AI calls per user.

## Recommendations of 2026-10-10 (not confirmed by the user)

- Order: foundation refactor (one handler per kind), then places + contacts, then tasks and reminders, then notes and links last (it is the fallback kind).
- Hand-off: places = `geo:` intent, contacts = `ContactsContract.Intents.Insert`, notes = `ACTION_SEND` text, tasks = share text first and Google Tasks API later.

## Decisions of 2026-10-12 (after step 2 was merged)

- "pls move to step 3": places and contacts are next. The user did not pick the limit of AI calls or the deploy as the next step.
- "add limit of AI calls per user somewhere to ensure I will implement it for subscription later". The limit is built together with the subscription (see `subscription.md`). It is recorded in root `PLAN.md`, section "Later". The numbers were not decided at that time.
- "I wanna implement all the features of the app first before deploying to staging" (see `backend-hosting.md`).

## Step 3 (places and contacts, decided 2026-10-12)

- Plan approved the same day.
- The user chose to skip the design practice step for this step.
- Place: name, address, note. Hand-off: `geo:` search, browser fallback.
- Contact: name, company, job title, up to 3 phones, up to 3 emails. Hand-off: the filled "new contact" form, no permission.
- Several places or contacts on one screenshot: the user chooses from a list (up to 5). One saved item per screenshot.
- The other app opens from a button on the saved item.
- Every field is editable on the review screen.
- Open when this was written: the colours of the two kinds. The user picks from rendered options.

## Step 5 (notes and links, decided 2026-10-13)

- Plan approved the same day. Branch `feature/notes` from `main`.
- The user chose to skip the design practice step again.
- Picked by the user from options:
  - Fields = title, text, links.
  - A readable screenshot with no other kind becomes a note (fallback).
  - The AI copies the text and writes only the title.
  - Buttons = "Send to a notes app" + "Open link" per link.
  - Colour = olive (`#EEF0C4` with `#454A0C`), picked from three rendered sets.
- Approved with the plan (my choices, the user changed none):
  - A note is the last choice of the AI.
  - "Note" is never a chip next to another kind. It is only in "More".
  - One note per screenshot.
  - A note needs a text or a link. The title can be empty.
  - Limits: title 200, text 4,000 (the server cuts longer text), link 2,000, 5 links.
  - Only `http` / `https` links. `https://` is added when missing.
  - No onboarding sample.
  - `maxOutputTokens` 2,048 to 4,096.

## Status

- State at the end of 2026-10-13: see `status-history.md`.
- Step 4 (tasks and reminders) was built (the memory index said "steps 3 and 4 built"). The decisions for step 4 were not recorded in memory.

## Notes

- Do not ask the decided questions again. Ask only about details that are marked "not approved yet".
- Check the code and `PLAN.md` first. Some of this may be built already.
- Why: the user wants Remnas to be a middleman app for many daily cases, not only calendar and vocabulary.
