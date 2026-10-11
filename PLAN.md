# Remnas v1

**The app is the Compose one.** The Expo SDK 57 app that shipped v1 was replaced app for app, and
removed on 2026-09-16 once Compose reached parity with it at M4. Its build order and its approved
differences from Expo are in `android/PLAN.md`; the app itself is still readable at the
`expo-parity` tag. The marketing page it also carried was extracted to `landing/` at the same time
and still deploys to GitHub Pages.

Remnas v1 accepts a single screenshot from either the Android Share Sheet or the in-app screenshot picker. The user previews the screenshot and confirms it before Remnas uploads or analyzes it.

The NestJS backend stores the confirmed screenshot in a repository-local runtime folder and returns a URL for it. This is a temporary v1 development arrangement; the future storage service and URL access model remain undecided. Stored screenshots must not be committed to Git.

The NestJS analysis agent uses LangChain and returns only one supported action per screenshot. When a screenshot contains multiple possible actions, the agent chooses which single action to return. Calendar and vocabulary extraction both use Gemini 3.5 Flash Lite (`gemini-3.5-flash-lite`) with a paid Google AI API key on the server, in one call that classifies the screenshot and extracts the chosen action. A vocabulary term is preserved exactly as it appears in the screenshot, while its definition, example, and part of speech are written in English.

Identical screenshot bytes reuse the existing live draft or confirmed item. Expired unconfirmed drafts are deleted so the same image can be analyzed again.

If the agent finds neither supported action, Remnas deletes the uploaded screenshot and displays a meaningful message explaining that the screenshot's actions are not supported yet. If the user rejects a draft, Remnas also deletes its uploaded screenshot. A confirmed screenshot and its saved Remnas result are retained until the user deletes the item.

## Calendar

**Status:** Shipped.

Remnas detects a calendar action and presents it as a draft card for the user to review.

Required fields:

- Title
- Date and time

Optional fields:

- Reminder
- End date and time or duration
- Timezone
- Location
- Notes

When the user confirms the draft, Remnas saves the calendar item inside Remnas and creates the event in the Android calendar.

## Vocabulary

**Status:** Shipped (2026-09-16).

Remnas detects a vocabulary action and presents up to four candidate terms from the screenshot, together with the sentence they appear in. Each candidate arrives as a complete card. The user taps the word they meant and reviews that card.

A user who does not see their word types it instead, and Remnas defines that word using the screenshot's sentence as context.

Candidates are single content words. Multi-word phrases and idioms are out of scope for v1.

Required fields:

- Term
- Definition

Optional fields:

- Example
- Part of speech
- Pronunciation

When the user confirms the draft, Remnas saves the vocabulary item inside Remnas for later viewing.


## Configure Server to run app

resume in chat
claude --resume Set-up-vps

## Onboarding

**Status:** Built on Android on 2026-10-11. The user chose the flow from a drawing ("direction B").

- A new install opens on three intro pages, before Sign in. They say what goes in (a screenshot),
  what Remnas finds (six kinds), and where the result goes (an app the user already has).
- The intro names six kinds: event, word, place, contact, task and note. Only event and word work
  today. The user chose to show all six in the intro. The sample picker lists only the kinds that
  work.
- After the first sign-in, the user picks a sample screenshot: an event poster, or a sentence with
  a new word. Both samples are synthetic images that the app draws.
- Remnas analyzes the sample with the real AI, like a real screenshot. Each screen of this demo
  has a header with a progress bar, a large title and the line "Demo · step 1 of 3". The event
  demo has three steps and the word demo has four.
- The user saves the sample to the library or discards it. Saving the event sample also creates a
  real Android event, dated next week's Saturday. Skip leaves the demo and discards the sample.
- A share guide is the last step. It shows how to send a screenshot to Remnas from another app.
- Home shows a "Get started" checklist until every step is done or the user hides it.
- The progress is saved on the device, once per install. Sign out does not reset it.
- Details are in `android/PLAN.md` → "Onboarding".

## Flowchart

```mermaid
flowchart TD
    A[Provide screenshot] --> B{Input method}
    B -->|Android Share Sheet| C[Preview screenshot]
    B -->|In-app picker| C
    C --> D{Confirm screenshot?}
    D -->|No| E[Cancel]
    D -->|Yes| F[Upload to NestJS backend]
    F --> G[Store screenshot in repository-local runtime folder]
    G --> H[Return screenshot URL]
    H --> I[Analyze screenshot with the LangChain agent]
    I --> J{Single result selected by agent}

    J -->|Calendar| CA[Show one calendar draft card]
    CA --> CB{Confirm draft?}
    CB -->|No| X[Delete the uploaded screenshot]
    CB -->|Yes| CC[Save calendar item inside Remnas]
    CC --> CD[Create event in Android calendar]
    CD --> CE[Retain item and screenshot until deletion]
    CE --> CF[User deletes the Remnas item]
    CF --> CG[Delete Remnas result and screenshot]
    CG --> CH[Delete Android calendar event]
    CH --> Z[The screenshot URL no longer resolves]

    J -->|Vocabulary| VA[Show up to four candidate words]
    VA --> VB{Is the word listed?}
    VB -->|No| VT[User types the word]
    VT --> VU[Define the typed word from the sentence]
    VU --> VC
    VB -->|Yes| VC[Show one vocabulary draft card]
    VC --> VD{Confirm draft?}
    VD -->|No| X
    VD -->|Yes| VE[Save vocabulary item inside Remnas]
    VE --> VF[Make item available for later viewing]
    VF --> VG[Retain item and screenshot until deletion]
    VG --> VH[User deletes the Remnas item]
    VH --> VI[Delete Remnas result and screenshot]
    VI --> Z

    J -->|Unsupported| UA[Delete the uploaded screenshot]
    UA --> UB[Show a meaningful unsupported-action message]

    X --> Z
```

## Planned for v2: more categories

**Status:** Planned. Decided on 2026-10-10. Only step 1a is built.

Everything above this section describes what the user sees in v1, and that has not changed. This section records product decisions for the next version.

Step 1a (built on 2026-10-10) changed how items are stored and served. It changed no behavior:

- One `Item` table holds confirmed items of every kind. It replaces `CalendarItem` and `VocabularyItem`.
- One `/items` API replaces `/calendar-items` and `/vocabulary-items`.
- Each kind has one `KindHandler` in the backend. `ItemsModule` lists the handlers.

### Direction

- Remnas is a middle app. It converts a screenshot into something that the user's daily apps can use. It does not replace those apps.
- Target user: young people or young working adults on Android.

### Decisions

| Question | Decision |
| --- | --- |
| New categories | Places, contacts, tasks and reminders, notes and links. Calendar and vocabulary stay. |
| Hand-off to the other app | Mix by category. Use an Android intent where Android supports it well. Use an API only where the intent is not good enough. |
| Several actions in one screenshot | The AI picks one action and Remnas shows that draft at once. The user can switch to another kind. |
| Switch method | Extract on demand. A new endpoint runs the AI again on the stored screenshot for the kind the user picked. |
| Switch scope | Any kind. Chips show the detected kinds first. A "More" chip opens the other kinds. If the AI finds nothing for the picked kind, Remnas shows a message. |
| Library | All six kinds save an item inside Remnas. |
| Database | One generic `Item` table with a JSON payload. Calendar and vocabulary items move into it. One `/items` API replaces `/calendar-items` and `/vocabulary-items`. Built in step 1a. |
| `Item` columns | `kind`, `analysisId`, `screenshotId`, `payload`, `payloadVersion`, `externalId`, `createdAt`. `externalId` holds the id in the other app, for example the Android event id. There is no `title` column: the same text is in `payload`. |
| Payload checks | Each kind validates `payload` with zod on every write and every read, because PostgreSQL does not check JSON fields. A payload that does not match makes the request fail. |
| Unknown kind in the app | The library list skips an item of a kind that the installed app version does not know. A single read of it returns an error. |
| Vocabulary to Anki | A "Save to Anki" switch at confirm time, and a "Send to Anki" action in the library for words saved before. Remnas keeps the word in its library after it sends it. |
| Quizlet and other apps | A general text export from the library: tab-separated text that the user copies or shares. Quizlet has no public API and imports only by paste on its website. |

### Categories

The "Goes to" column is decided. The "Hand-off" column is a proposal and is not approved yet.

| Category | Example screenshot | Goes to | Hand-off (proposed) |
| --- | --- | --- | --- |
| Calendar (shipped) | Event invite, class schedule | Android calendar | Direct write, as in v1 |
| Vocabulary (shipped) | Sentence with a new word | Anki, and a text export for Quizlet and other apps | AnkiDroid API, text export |
| Places | Cafe from a social media post, address in a chat | Google Maps or any map app | `geo:` intent |
| Contacts | Business card, email signature | Android Contacts | `ContactsContract.Intents.Insert` intent |
| Tasks and reminders | "Send the report before Friday" | A to-do app or the calendar | Share text first, Google Tasks API later |
| Notes and links | Any useful text, link, or code | Any notes app | `ACTION_SEND` text intent |

### Proposed, not approved yet

These points come from the same discussion. They need approval before anyone builds them.

- Build order:
  - 1a: the `Item` table, the `/items` API, and one handler per kind. Built.
  - 1b: `alternativeKinds` in the AI output, the switch endpoint, the chips, and a `HandOff` interface in the Android `domain` layer.
  - 2: vocabulary to Anki, and the text export.
  - 3: places and contacts.
  - 4: tasks and reminders.
  - 5: notes and links. It is last because it is the fallback kind.
- The Anki note id goes into `Item.externalId` for vocabulary items.
- Switch endpoint path: `POST /analyses/:id/kind`.
- Anki: use the AnkiDroid API and not the share intent. The API writes the card while the user stays in Remnas, and it can add many cards in one call. It needs one runtime permission.
- AI calls: keep one call that classifies and extracts. Split it into two calls (classify, then extract) only if the test set shows lower accuracy.
- Test set: 10–15 synthetic screenshots per category, to measure classification accuracy before and after each new kind.

### Open questions

- AnkiDroid is not installed: hide the Anki option, or show a message?
- The card layout in Anki: a Remnas note type with all fields, or the basic front and back type?
- Tasks: which to-do apps accept shared text? This needs a test on a device.
- How does Remnas remember that a word was already sent to Anki, so the same word is not added twice?
