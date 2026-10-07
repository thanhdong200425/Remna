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
