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

## Onboarding

**Status:** Built on Android on 2026-10-11. The user chose the flow from a drawing ("direction B").

- A new install opens on three intro pages, before Sign in. They say what goes in (a screenshot),
  what Remnas finds (seven kinds), and where the result goes (an app the user already has).
- The intro names seven kinds: event, word, place, contact, task, reminder and note. All seven
  work since step 5 (2026-10-13). The user chose to show every kind in the intro. The sample
  picker lists only the kinds that have a sample: an event and a word.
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

**Status:** Built. Decided on 2026-10-10. Steps 1a, 1b, 2, 3, 4 and 5 are built, so all seven kinds work.

Everything above this section describes what the user sees in v1. One rule of it changed in step 5: a screenshot with readable text and no other kind is not "unsupported" any more. It becomes a note. This section records product decisions for the next version.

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

Step 2 (built on 2026-10-11) sends saved words to other apps:

- The word review screen has a switch "Also save to Anki". The screen of a saved word has "Send to Anki".
- Remnas talks to AnkiDroid through its content provider. A card uses a note type named "Remnas" with six fields: Word, Definition, Pronunciation, Part of speech, Example, Sentence.
- `PUT /items/:id/anki-note` stores the Anki note id of a word in `Item.externalId`. The item answer returns it as `ankiNoteId`.
- The library has "Export". It gives every saved word as text, one line per word: the word, a tab, the definition. The user copies or shares it.
- Checked on 2026-10-11 against AnkiDroid 2.25.1 on Android 17: the permission dialog (Remnas was installed before AnkiDroid), the deck list, the note type, a send, a second send of the same word, a deleted note, the API switch of AnkiDroid, and a filtered deck. `ContentProviderAnkiDroidTest` in `android/` repeats the provider part. It skips itself until AnkiDroid is installed on the test device and Remnas has the permission.

Step 3 (built on 2026-10-12) adds two kinds, a place and a contact:

- The AI reads four kinds now. A place draft and a contact draft hold up to 5 candidates, the main one first. The review screen shows the first one, and "Choose a different place" opens a list of the others.
- Every field of the review screen can be changed. `finalize` stores the values of the request: `{ name, address, note }` for a place, and `{ name, company, jobTitle, phones, emails }` for a contact.
- A saved place has "Open in Maps": a `geo:` search for the name and the address, and a Google Maps web search on a phone with no map app.
- A saved contact has "Add to Contacts": the "new contact" form of the phone with the fields filled in. Remnas needs no permission for it, and it cannot know if the user saved the contact.
- The Android app has a `HandOff` type in its `domain` layer: what another app gets from a saved item, as plain values. One launcher turns it into an Intent. "Open in Android Calendar" uses it too.
- The library has one filter chip per kind, in a row that scrolls sideways.
- `yarn eval:kinds` has 36 synthetic screenshots: 6 with a place, 6 with a contact and 4 with two of the new kinds are new.

Step 4 (built on 2026-10-12) adds two kinds, a task and a reminder:

- A task is something to do, with or without a deadline: "Send the report before Friday". A reminder is a nudge at an exact moment: "Call mom at 6 pm".
- They are two kinds, each with its own chip, colour and library filter. The library chips are All, Events, Words, Places, Contacts, Tasks, Reminders.
- A draft holds up to 5 candidates, like a place. The user saves one item per screenshot and can change every field.
- A saved task has "Send to a to-do app" and, when it has a due date, "Add to calendar". A saved reminder has "Add to calendar" and "Send to a reminder app".
- "Add to calendar" writes the event into the Android calendar that events use, with an alert at the exact time. `PUT /items/:id/calendar-event` stores the event id in `Item.externalId`. A delete in Remnas deletes the event too.
- `yarn eval:kinds` has 16 new cases: 6 tasks, 6 reminders and 4 hard ones. That makes 52. Last run (gemini-3.1-flash-lite): chosen kind 51 of 52 and forced kind 24 of 25, each miss a Gemini timeout; every draft that came back had no mistake.
- The forced-kind prompt says that the kind the user asked for wins over the rules that choose a kind. Without it, a switch from an event to a place or a contact answered "event" in 7 of 25 cases.

Step 5 (built on 2026-10-13) adds one kind, a note. It is the last kind of this plan:

- A screenshot with readable text and none of the six other kinds becomes a note: a title, the text, and up to 5 links. Before step 5 such a screenshot answered "not supported".
- The AI copies the text of the screenshot letter for letter, and it writes only the title. Code, a password and a recipe stay exact.
- A note is the last choice of the AI. Every screenshot that gave another kind before still gives that kind.
- "Note" is never a chip next to another kind. It is always in the "More" sheet, and a switch to it gives a note for every screenshot with text.
- "Not supported" stays only for a screenshot with no text worth keeping (a photo, a game, a screen with only the controls of an app), or one the AI cannot read.
- A draft holds one note, with no list of candidates. The review screen has a title field, a text field, and one field per link.
- A saved note has "Send to a notes app": the Android share sheet with the title, the text and the links. A tap on a link opens the browser. The user can select a part of the text and copy it.
- The library has an eighth chip, "Notes". The kind has the colour olive.
- The server and the app accept only `http` and `https` links. The app opens a saved link, and the text can come from a screenshot that another person wrote.
- The answer of the AI can be 4,096 output tokens long (2,048 before), because a copied text is longer than the fields of the other kinds.
- `yarn eval:kinds` has 12 new cases: 7 notes, 1 screen with only the names of buttons, and 4 hard ones. One old case, a receipt, moved from "not supported" to a note. That makes 64.
- Three rules came from the test set and from the check on a phone, all on 2026-10-13:
  - A text that names a venue and says something about it is a place and not a note. Without this rule, a short review of a cafe became a note.
  - The prompt of a switch names the asked kind in its first line and in its last lines. With seven kinds the prompt is long, and with the request only at the end a switch to "Place" answered "Event" in 4 of 13 cases.
  - For a switch to "Note", every screenshot with readable text holds a note. Without this rule, a switch from an invitation to a note answered "nothing found", because the AI read "this is an event" as "this holds no note".
- Last full run (gemini-3.1-flash-lite, 63 cases, before the third rule and its case): chosen kind 63 of 63, forced kind 31 of 31. Drafts with no mistake: event 26 of 26, word 12 of 13, place 15 of 15, contact 11 of 11, task 10 of 10, reminder 9 of 9, note 10 of 11. The word mistake was the sentence of one switch, and it is fixed: the first line of the switch prompt is shorter now. The note mistake is a title (see "Open questions").
- The first line of a switch and the third rule were checked on the 8 cases they change, and all 8 passed. A full run with them stopped at about case 48 of 64: the Gemini key of `.env` answered 429 "quota exceeded". Every call before that gave the same result as the run above.
- Checked on the Pixel 10 Pro XL emulator on 2026-10-13, with synthetic screenshots: a recipe becomes a note, the title can be changed, Save, the link opens the browser, the share sheet shows the note text, the "Notes" chip shows the note, a screen with only button names gives "Nothing to save in this one", and Delete.
- Still open, because the Gemini key (500 requests per day) was used up: one full run of the test set with the final prompt, and the switch from an event to a note on a phone. The switch failed on the phone before the third rule, and after the rule it passed only in the test set.

The landing page (`landing/`) names all seven kinds since 2026-10-12:

- It shows the seven kinds the same way, like the Android intro. Its FAQ says that all seven work in the current build (since 2026-10-13).
- The order is the hero, the problem, a pinned scroll story, the use cases, privacy and the FAQ, then a Google Play button. The header, the hero and the last section link to Google Play with UTM in the `referrer` parameter (`landing/src/play-link.ts`). The waitlist form was removed on 2026-11-22. The story follows one reminder screenshot in five steps: shared from the Share menu, read, found as a reminder, filled into a draft, and sent to an app. It replaced the "How it works" section on 2026-10-12, and the "How it works" link opens it.
- The "Use cases" section has one row per kind: an example screenshot, what Remnas makes, and the app from the "Goes to" column below.
- The demo has one tab per kind. The reminder tab uses the fields of the app: a title, a date and a time. So does the note tab: a title, the text and a link. The place, contact and task tabs still use the fields written for the page.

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
| Library | All seven kinds save an item inside Remnas. |
| Database | One generic `Item` table with a JSON payload. Calendar and vocabulary items move into it. One `/items` API replaces `/calendar-items` and `/vocabulary-items`. Built in step 1a. |
| `Item` columns | `kind`, `analysisId`, `screenshotId`, `payload`, `payloadVersion`, `externalId`, `createdAt`. `externalId` holds the id in the other app, for example the Android event id. There is no `title` column: the same text is in `payload`. |
| Payload checks | Each kind validates `payload` with zod on every write and every read, because PostgreSQL does not check JSON fields. A payload that does not match makes the request fail. |
| Unknown kind in the app | The library list skips an item of a kind that the installed app version does not know. A single read of it returns an error. |
| Vocabulary to Anki | A "Save to Anki" switch at confirm time, and a "Send to Anki" action in the library for words saved before. Remnas keeps the word in its library after it sends it. Built in step 2. |
| Quizlet and other apps | A general text export from the library: tab-separated text that the user copies or shares. Quizlet has no public API and imports only by paste on its website. Built in step 2. |
| AnkiDroid is not installed | The review screen hides the switch. The screen of a saved word always shows "Send to Anki", and a tap explains it with an install button. |
| AnkiDroid API is off | AnkiDroid has a setting that turns its API off. Remnas then sees no AnkiDroid provider. The word screen shows its own text for this state, with no install button. |
| Anki card layout | A note type named "Remnas" with six fields, one per value. The user can change the card design in Anki. Remnas never changes a note type that exists. |
| Anki deck | The user picks a deck from the AnkiDroid list, and Remnas remembers it. "Change" next to the deck name opens the list again. Filtered decks are not listed, and Remnas creates no deck. |
| Send from the library | One word at a time, on the screen of the word. |
| Order at confirm time | Remnas saves the word first. Then the word screen that opens sends it to Anki. A failure in Anki cannot lose the word. |
| Anki permission | Remnas asks when the user turns the switch on or taps "Send to Anki", and only when AnkiDroid is installed. |
| Where the Anki note id is stored | `Item.externalId` of the vocabulary item. The app sets it with `PUT /items/:id/anki-note` after the item exists. |
| Anki already has the word | Remnas adds no second note. It links the item to the note that exists. This also repairs a send that stopped between Anki and the backend. |
| Two saved words with the same text | One Anki card. The second word gets the message "Anki already has this word from another saved word." Limit: two meanings of one word give one card. |
| Note deleted in Anki | The word screen checks that the note still exists, when it opens and every time the user comes back to it. If not, "Send to Anki" comes back. |
| Server not reached during a send | The card is in Anki by then. The word screen says "The card is in Anki, but Remnas could not save that. Check your connection, then send the word again." The second send links the card and adds nothing. |
| Word deleted in Remnas | The Anki note stays. The card and its study history belong to the user in Anki. |
| Anki tag | Every note Remnas adds has the tag `remnas`. |
| Anki values after sign-out | The deck and the switch value stay. They belong to the phone, like the chosen calendar. |
| Export content | All saved words, newest first. The filter and the search of the library do not change it. |
| Export format | One line per word: word, tab, definition. A tab or a line break inside a value becomes a space. |
| Export and spreadsheet formulas | A `'` goes in front of `=`, `+`, `-` or `@` at every place where a cell can start. A spreadsheet would run such a cell as a formula, and the text can come from a screenshot of a message another person wrote. A cell can start at the start of a value, and also after a comma or a semicolon, because the user can save the text as a `.csv` file. The check reads the text as a spreadsheet does: it skips spaces and invisible characters, it counts the full-width signs, and a quote at the start of a cell also gets the `'`. Every kind of line break becomes a space. A word that starts with `#` gets the `'` too, because Anki reads such a line as a note about the file. |
| Export and Anki import | Anki can read an imported field as HTML and run a script in it. In the export, `<` and `>` become the full-width `＜` and `＞`, which look the same and are no HTML. The opening bracket of an Anki tag (`[sound:`, `[anki:`, `[latex]`, the dollar tags) becomes the full-width `［`. Other brackets stay. Anki also runs MathJax on a card, and a MathJax command can make a link that runs a script. Every MathJax start sign and command needs a backslash, so each backslash becomes the full-width `＼`. The `&` of an HTML entity becomes `＆`, because an entity for the backslash would be a backslash again in Anki. "R&D" keeps its `&`. |
| Text in an Anki field | A field is HTML with Anki markup on top. Remnas writes `& < > [ ] { }` as HTML entities, so a card shows the same text and nothing in it is run, played or read as a template. A backslash becomes the full-width `＼`, so no MathJax can start. An entity would not help there: MathJax reads the text the card shows. Cost: a word with a backslash, such as a Windows path, shows `＼` in Anki. |
| Export size | At most 100,000 characters, about 1,000 words. Over that, Copy and Share are off and the sheet says why. Android limits the clipboard and a share to about 1 MB. |
| Which app counts as AnkiDroid | Only the package `com.ichi2.anki`, signed with a key of AnkiDroid. Its provider and its permission must both belong to that package, and the permission must ask the user. Two keys are known: AnkiDroid's own key (Google Play, GitHub releases) and F-Droid's key for its build. Any other app or build is treated as "not installed", and Remnas sends it nothing. |
| AnkiDroid library | Not used. Remnas calls the AnkiDroid content provider from its own code (`ContentProviderAnkiDroid.kt`). The library needs a second repository host, and its package file says GPL-3.0. |
| Fields of a place | Name, address, note. A place needs a name or an address, because "an address in a chat" has no name. |
| Fields of a contact | Name, company, job title, up to 3 phones, up to 3 emails. A contact needs a name and at least one phone or email. |
| Phone and email check | A phone has at most 40 characters and at least 3 digits. An email has one `@` with text on both sides and no space. The app and the server use the same two rules. They are not strict, because formats differ by country. |
| Several places or contacts on one screenshot | The user chooses from a list of up to 5. One saved item per screenshot. The list is a sheet on the review screen and needs no request: the draft holds every candidate. |
| Edit before Save | Every field. The saved values are the ones of the `finalize` request, not the ones of the draft. An emptied phone or email field is dropped at Save. The review screen has one field per value the AI found, at least one phone field and one email field, and no "add" button. |
| When the other app opens | From a button on the saved item: "Open in Maps", "Add to Contacts". Not by itself after Save. |
| Hand-off of a place | A `geo:` search for "name, address". The browser opens a Google Maps search when the phone has no map app. No app can add a place to a list in a map app, so the user saves it there. |
| Hand-off of a contact | The "new contact" form of the Contacts app, filled in. No permission. The form closes after Save and the user is back in Remnas. Remnas cannot know the result, so the button stays "Add to Contacts", and a delete in Remnas leaves the contact of the phone. |
| No app can open it | The item screen shows "No app on this phone can open this." This also fixes "Open in Android Calendar", which made the app crash on a phone with no calendar app. |
| Which kind the AI picks first | A date for something to attend is an event. A business card, a profile or a signature is a contact. A venue or an address with no date is a place. |
| When "Place" and "Contact" are chips | "Place" when the screenshot gives a street address or names a venue that a map can find (a cafe, a concert hall; not a room). "Contact" when it gives a phone number or an email address. Every other kind is in the "More" sheet. |
| Colours of the two kinds | Place: moss green (`#E2EFD9` with `#2F5220`). Contact: violet (`#E9E6F7` with `#36297A`). The user picked them from three rendered sets on 2026-10-12. |
| Library filter | One chip per kind: All, Events, Words, Places, Contacts, Tasks, Reminders, Notes. The row scrolls sideways. |
| Task and reminder: one kind or two | Two kinds. A task is something to do, with only a deadline or no date. A reminder is something to do at an exact time, or text that says "remind me". Decided on 2026-10-12. |
| Fields of a task | Title, due date, due time, note. A task needs a title. A due time needs a due date. |
| Fields of a reminder | Title, date, time, note. A reminder needs a title, a date and a time. |
| Several tasks or reminders on one screenshot | The user chooses from a list of up to 5, like a place. One saved item per screenshot. A to-do list in a chat is not saved as one item with steps. |
| Relative dates | "Friday" or "tomorrow" is read with the time zone and the time the app sends. The item stores the time zone, so a later hand-off uses the right time. |
| Which kind the AI picks: event, task, reminder | Something to attend is an event. Something to do at an exact time, or "remind me", is a reminder. Something to do with only a deadline or no date is a task. A screenshot with a time for something to do can show both the "Task" and the "Reminder" chip. An event does not show "Reminder": the AI would list it for almost every event. The user can still pick "Reminder" from "More". |
| Hand-off of a task | "Send to a to-do app": the Android share sheet with plain text (title, due date and time, note). The user picks the app. "Add to calendar" when the task has a due date. |
| Hand-off of a reminder | "Add to calendar", and "Send to a reminder app" with the same plain text. The other app may not read the time from the text. |
| Which to-do apps take shared text | Checked on a Samsung Galaxy A55 on 2026-10-12: Todoist (as a task), Samsung Reminder, Notion, Samsung Calendar and Samsung Notes. Google Tasks takes no shared text. It needs the Google Tasks API, which is not part of step 4. |
| "Add to calendar" for a task or a reminder | A direct write into the Android calendar that events use, with the same permission and the same calendar choice. Not the "new event" form: that form cannot set the alert time. A reminder and a task with a due time are an event of 30 minutes with an alert at the start. A task with only a due date is an all-day event with no alert. |
| When the calendar event is written | From the button on the saved item, not at Save. Then the app sends `PUT /items/:id/calendar-event` with the event id, and the server stores it in `Item.externalId`. If that request fails, the app deletes the event it just wrote and shows a message. |
| Calendar event of a task or a reminder later | When it exists, the button is "Open in calendar". The item screen checks that it still exists when it opens and when the user comes back. If the user deleted it in the calendar, "Add to calendar" comes back. A delete in Remnas deletes the calendar event first, like a saved event. |
| A reminder time that has passed | The review screen says "This time has passed". Save still works. |
| Colours of task and reminder | Task: terracotta (`#FBE3D6` with `#7A3412`). Reminder: plum (`#F6E1EC` with `#6E1F4B`). The user picked them from three rendered sets on 2026-10-12. |
| Seven kinds in the intro and on the landing page | They name event, word, place, contact, task, reminder and note. All seven work since step 5 (2026-10-13). |
| Fields of a note | Title, text, links. A note needs a text or a link. The title can be empty: the library row then shows the first line of the text, or the first link. Decided on 2026-10-13. |
| When a screenshot becomes a note | When no other kind fits and the screenshot has text worth keeping. A note is the last choice of the AI, so the six other kinds work as before. |
| "Not supported" since step 5 | Only a screenshot with no text worth keeping (a photo, a game, a screen with only the controls of an app), or one the AI cannot read. |
| Text of a note | The AI copies the words of the screenshot and leaves out the parts of the app around them (status bar, title bar, menus, buttons, ads). It writes only the title, in the language of the text. No summary. |
| "Note" as a chip | Never next to another kind: almost every screenshot has text, so the chip would be on every draft. "Note" is always in the "More" sheet. |
| Several notes on one screenshot | One note per screenshot, with no list to choose from. A note is the text of the whole screenshot. |
| Limits of a note | Title 200 characters, text 4,000, a link 2,000, at most 5 links. The server cuts a longer text of the AI at 4,000 and does not refuse it. The screenshot stays with the item. |
| What a link is | `http://`, `https://` or no scheme, then a host with a dot, with no space and no `user@host` form. The app and the server use the same rule. Every other scheme (`javascript:`, `intent:`, `file:`) is refused, because the app opens the link. |
| A link with no scheme | The server stores it with `https://`. |
| A bad link | One from the AI is dropped. One from the user is an error on its row, and Save does not go on. |
| Hand-off of a note | "Send to a notes app": the Android share sheet with plain text. The text is the title, an empty line, the text, an empty line, then each link that the text does not already show. A tap on a link row opens the browser. No "Copy" button: the share sheet has one, and the text on the saved note can be selected. |
| A link that is not a web link in the database | The row shows it and a tap opens nothing. The app checks each link again before it opens it. |
| Colour of a note | Olive (`#EEF0C4` with `#454A0C`). The user picked it from three rendered sets on 2026-10-13. |

### Categories

The "Goes to" column and the "Hand-off" column are decided, and all seven kinds are built.

| Category | Example screenshot | Goes to | Hand-off |
| --- | --- | --- | --- |
| Calendar (shipped) | Event invite, class schedule | Android calendar | Direct write, as in v1 |
| Vocabulary (shipped) | Sentence with a new word | Anki, and a text export for Quizlet and other apps | AnkiDroid content provider, text export. Built in step 2. |
| Places (shipped) | Cafe from a social media post, address in a chat | Google Maps or any map app | `geo:` search intent, and a Google Maps web search with no map app. Built in step 3. |
| Contacts (shipped) | Business card, email signature | Android Contacts | `ContactsContract.Intents.Insert` intent: the filled "new contact" form. Built in step 3. |
| Tasks (shipped) | "Send the report before Friday" | A to-do app or the calendar | `ACTION_SEND` text, and a direct calendar write when it has a due date. Google Tasks API later. Built in step 4. |
| Reminders (shipped) | "Call mom at 6 pm", "Take the medicine at 8:00" | The calendar or a reminder app | A direct calendar write with an alert at the time, and `ACTION_SEND` text. Built in step 4. |
| Notes and links (shipped) | Any useful text, link, or code | Any notes app, and the browser for a link | `ACTION_SEND` text, and `ACTION_VIEW` for a link. Built in step 5. |

### Build order and proposals

The build order is done. The two points after it are proposals from the same discussion, and they still need approval.

- Build order:
  - 1a: the `Item` table, the `/items` API, and one handler per kind. Built.
  - 1b: `alternativeKinds` in the AI output, the switch endpoint, and the chips. Built.
  - 2: vocabulary to Anki, and the text export. Built.
  - 3: places and contacts, and the `HandOff` type in the Android `domain` layer. Built.
  - 4: tasks and reminders. Built.
  - 5: notes and links. Built. It was last because it is the fallback kind.
- AI calls: keep one call that classifies and extracts. Split it into two calls (classify, then extract) only if the test set shows lower accuracy.
- Test set: 10–15 synthetic screenshots per category, to measure classification accuracy before and after each new kind. Step 1b built a first, smaller set: 20 screenshots for the two kinds that exist.

### Later

Decided on 2026-10-12. These two items are not part of a category step.

- **Limit of AI calls per user: built with step 1 of the subscription (2026-10-14).** See "Subscription: Remnas Pro" below.
- **Staging deploy:** the user brought it forward on 2026-10-14, for the test of Remnas Pro. See "Subscription: Remnas Pro".

### Subscription: Remnas Pro

Decided on 2026-10-14. Step 1 is built: the scan limit on the server, the new Profile, the paywall screen with a fake purchase in debug builds. Step 2 is built: Google Play Billing in the release build, the purchase check on the server, Google notifications, a signed release bundle, and the files for staging. No real purchase has been tested yet.

| Point | Decision |
| --- | --- |
| Plan and price | "Remnas Pro": $4.99 per month or $29.99 per year, one price for every country. 7 days free on the yearly plan only. |
| Limit | Free: 3 scans per week. Pro: 30 scans per week, shown to the user. The Pro number is not final; both are settings of the server. |
| What a scan is | A new screenshot with a result, or a kind switch with a result. A scan with no result, or with an AI error, does not count. |
| Many screenshots with no result | A second, hidden limit: 3 times the scan limit in AI calls per week. |
| Week | Monday 00:00 UTC to the next Monday. The app shows the time in the zone of the phone. |
| Onboarding samples | Free: the first 2 sample scans of an account, and a kind switch on them. |
| Payment | Google Play Billing with no service between (no RevenueCat). The server checks each purchase with the Google Play Developer API and acknowledges it. |
| Play product | Subscription `remnas_pro`, base plans `monthly` and `yearly`, offer `trial-7d` on `yearly`. Setup: `nestjs-backend/docs/play-billing-setup.md`. |
| Renewals, cancels, refunds | Google notifications through Pub/Sub pull, and an hourly check of every purchase past its end time. |
| Who is Pro | A purchase that is `ACTIVE`, `IN_GRACE_PERIOD`, or `CANCELED` with an end time in the future. |
| Staging | `https://staging.remnas.app` on the EC2 server `apps-prod`: pm2, Caddy, PostgreSQL and Redis in Docker. The user runs the commands of `nestjs-backend/docs/staging-runbook.md`. |
| Email | Resend. |
| Profile | Account, a Remnas Pro card, the scans left, then User settings, Subscription, Help & feedback, Privacy policy, Terms. Sign out and Delete account are in User settings. |
| Help & feedback | A form in the app. The server stores the message; nothing shows the messages yet. |
| Privacy policy and Terms | Two pages on remnas.app (`landing/public/privacy/`, `landing/public/terms/`). They are a draft with open points marked `[TO DECIDE]`. |

Not decided: the final Pro limit, the texts of the paywall, the open points of the two legal pages, a lower price for Vietnam.

### Open questions

- A sample for a place, a contact, a task, a reminder or a note in the onboarding demo. Steps 3, 4 and 5 added none.
- A list of several items from one screenshot ("save all 5 cafes"). Today the user saves one.
- A wrong row that only the server refuses shows the server text under the form, not under the row. The app has the same two rules, so this is rare.

- The title of a note is sometimes the name in the title bar of the app, and not the heading of the content (1 of 11 note drafts in the test set). The prompt says not to use it. The user can change the title on the review screen.
- The AI lists "Task" as a second kind for some reminders and emails (5 of 64 cases on 2026-10-13: a "Task" chip that the test set does not expect). The chosen kind is right in all of them. It is not known if step 5 changed this: the runs of step 4 did not record this number.
- `readStatus` in `analysis-agent.service.ts` reads `error.status`, but the Gemini library names it `statusCode`. So a 429 or a 5xx answer of Gemini is not tried a second time, which the code means to do. Found on 2026-10-13, not changed in step 5.
- An "add a link" button on the review screen of a note. Today it has one field per link the AI found, and one empty field when it found none.
- A summary of a long text by the AI. Today a note holds the copied text, and at most 4,000 characters of it.
- An editable sub-step list (a checklist) for a task. Step 4 has none.
- A repeat for a reminder (daily, weekly). Step 4 has none.
- "Send all to Anki" for many saved words at one time, and a file export for a library with more than about 1,000 words.
- AnkiDroid builds with another signing key, for example a build a developer made from the source, are not accepted. Add the certificate to `ANKI_DROID_SIGNERS` to accept one.
