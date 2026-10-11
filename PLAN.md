# Remnas v1

**The app is the Compose one.** The Expo SDK 57 app that shipped v1 was replaced app for app, and
removed on 2026-09-16 once Compose reached parity with it at M4. Its build order and its approved
differences from Expo are in `android/PLAN.md`; the app itself is still readable at the
`expo-parity` tag. The marketing page it also carried was extracted to `landing/` at the same time
and still deploys to GitHub Pages.

Remnas v1 accepts a single screenshot from either the Android Share Sheet or the in-app screenshot picker. The user previews the screenshot and confirms it before Remnas uploads or analyzes it.

The NestJS backend stores the confirmed screenshot in a repository-local runtime folder and returns a URL for it. This is a temporary v1 development arrangement; the future storage service and URL access model remain undecided. Stored screenshots must not be committed to Git.

The NestJS analysis agent uses LangChain and returns only one supported action per screenshot. When a screenshot contains multiple possible actions, the agent chooses which single action to return. Calendar and vocabulary extraction both use Gemini 3.5 Flash Lite (`gemini-3.5-flash-lite`) with a paid Google AI API key on the server, in one call that classifies the screenshot and extracts the chosen action. The model id is the server setting `GOOGLE_AI_MODEL`, and this model is its default. A vocabulary term is preserved exactly as it appears in the screenshot, while its definition, example, and part of speech are written in English.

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

**Status:** Planned. Decided on 2026-10-10. Steps 1a and 1b are built.

Everything above this section describes what the user sees in v1, and that has not changed. This section records product decisions for the next version.

Step 1a (built on 2026-10-10) changed how items are stored and served. It changed no behavior:

- One `Item` table holds confirmed items of every kind. It replaces `CalendarItem` and `VocabularyItem`.
- One `/items` API replaces `/calendar-items` and `/vocabulary-items`.
- Each kind has one `KindHandler` in the backend. `ItemsModule` lists the handlers.

Step 1b (built on 2026-10-10) is the first change the user sees:

- A draft shows kind chips. The user can switch the draft to another kind.
- The AI lists the other kinds it sees in a screenshot. The draft answer has them in `alternativeKinds`.
- `POST /analyses/:id/kind` moves a draft to another kind.
- `yarn eval:kinds` in `nestjs-backend/` measures the AI on 20 synthetic screenshots: the kinds it finds, and the title, date, times, place, word, definition and sentence of the drafts.
- A word that stands alone on the screen, for example on a flashcard, is the first candidate. Its draft has no sentence, because a line that explains the word is not a sentence that uses it.

### Direction

- Remnas is a middle app. It converts a screenshot into something that the user's daily apps can use. It does not replace those apps.
- Target user: young people or young working adults on Android.

### Decisions

| Question | Decision |
| --- | --- |
| New categories | Places, contacts, tasks and reminders, notes and links. Calendar and vocabulary stay. |
| Hand-off to the other app | Mix by category. Use an Android intent where Android supports it well. Use an API only where the intent is not good enough. |
| Several actions in one screenshot | The AI picks one action and Remnas shows that draft at once. The user can switch to another kind. |
| Switch method | Extract on demand. `POST /analyses/:id/kind` runs the AI again on the stored screenshot for the kind the user picked. Built in step 1b. |
| Switch scope | Any kind. Chips show the detected kinds first. A "More" chip opens the other kinds. If the AI finds nothing for the picked kind, Remnas shows a message. |
| Wait during a switch | A scanning screen replaces the draft. The user cannot press Save while the AI runs. |
| Edits and a switch | A switch throws the edits of the draft away. Remnas asks first, but only when the draft was edited. |
| AI cost of a switch | Each kind costs at most one AI call per screenshot. The server keeps the draft of every kind it tried, and remembers a kind with no result. A switch back is instant. This also holds for requests at the same moment: the server locks the draft before the AI call, and a second request gets `KIND_SWITCH_IN_PROGRESS`. |
| Lost answer during a switch | The app saves the asked kind before the request. Resume sends the same request again, and the server answers it with no second AI call. |
| Draft with an Android event | The chips are hidden. A switch would leave the event in the calendar with no item for it. |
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
  - 1b: `alternativeKinds` in the AI output, the switch endpoint, and the chips. Built.
  - 2: vocabulary to Anki, and the text export. Also the `HandOff` interface in the Android `domain` layer. It moved here from 1b on 2026-10-10: Anki is the second hand-off, so its correct form is clear only then.
  - 3: places and contacts.
  - 4: tasks and reminders.
  - 5: notes and links. It is last because it is the fallback kind.
- The Anki note id goes into `Item.externalId` for vocabulary items.
- Anki: use the AnkiDroid API and not the share intent. The API writes the card while the user stays in Remnas, and it can add many cards in one call. It needs one runtime permission.
- AI calls: keep one call that classifies and extracts. Split it into two calls (classify, then extract) only if the test set shows lower accuracy.
- Test set: 10–15 synthetic screenshots per category, to measure classification accuracy before and after each new kind. Step 1b built a first, smaller set: 20 screenshots for the two kinds that exist.

### Open questions

- AnkiDroid is not installed: hide the Anki option, or show a message?
- The card layout in Anki: a Remnas note type with all fields, or the basic front and back type?
- Tasks: which to-do apps accept shared text? This needs a test on a device.
- How does Remnas remember that a word was already sent to Anki, so the same word is not added twice?
