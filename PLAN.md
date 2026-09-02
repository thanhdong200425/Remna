# Remna v1

Remna v1 accepts a single screenshot from either the Android Share Sheet or the in-app screenshot picker. The user previews the screenshot and confirms it before Remna uploads or analyzes it.

The NestJS backend stores the confirmed screenshot in a repository-local runtime folder and returns a URL for it. This is a temporary v1 development arrangement; the future storage service and URL access model remain undecided. Stored screenshots must not be committed to Git.

The NestJS analysis agent uses LangChain and returns only one supported action per screenshot. When a screenshot contains multiple possible actions, the agent chooses which single action to return. Calendar extraction uses Gemini 3.5 Flash Lite (`gemini-3.5-flash-lite`) with a paid Google AI API key on the server. Vocabulary has no model yet.

Identical screenshot bytes reuse the existing live draft or confirmed item. Expired unconfirmed drafts are deleted so the same image can be analyzed again.

If the agent finds neither supported action, Remna deletes the uploaded screenshot and displays a meaningful message explaining that the screenshot's actions are not supported yet. If the user rejects a draft, Remna also deletes its uploaded screenshot. A confirmed screenshot and its saved Remna result are retained until the user deletes the item.

## Calendar

Remna detects a calendar action and presents it as a draft card for the user to review.

Required fields:

- Title
- Date and time

Optional fields:

- Reminder
- End date and time or duration
- Timezone
- Location
- Notes

When the user confirms the draft, Remna saves the calendar item inside Remna and creates the event in the Android calendar.

## Vocabulary

Remna detects a vocabulary action and presents it as a draft card for the user to review.

Required fields:

- Term
- Definition

Optional fields:

- Example
- Part of speech

When the user confirms the draft, Remna saves the vocabulary item inside Remna for later viewing.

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
    CB -->|Yes| CC[Save calendar item inside Remna]
    CC --> CD[Create event in Android calendar]
    CD --> CE[Retain item and screenshot until deletion]
    CE --> CF[User deletes the Remna item]
    CF --> CG[Delete Remna result and screenshot]
    CG --> CH[Delete Android calendar event]
    CH --> Z[The screenshot URL no longer resolves]

    J -->|Vocabulary| VA[Show one vocabulary draft card]
    VA --> VB{Confirm draft?}
    VB -->|No| X
    VB -->|Yes| VC[Save vocabulary item inside Remna]
    VC --> VD[Make item available for later viewing]
    VD --> VE[Retain item and screenshot until deletion]
    VE --> VF[User deletes the Remna item]
    VF --> VG[Delete Remna result and screenshot]
    VG --> Z

    J -->|Unsupported| UA[Delete the uploaded screenshot]
    UA --> UB[Show a meaningful unsupported-action message]

    X --> Z
```
