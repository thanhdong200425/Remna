# Home screen redesign

- Decided: 2026-10-13
- The design and its reasons are in `android/PLAN.md`, section "Home".

## What the user said (own words)

- "the card in home screens contains too much information" (the hero card with the seven-kind headline).
- The Recent section "feels like empty, and not attracted to users".

## Decision

- The user asked for ideas and got two options drawn on a canvas. They chose option A: "Oke so I wanna the option A, pls implement that".
- They also asked what happens for a user with no event or reminder. The answer was to show "Recently saved" in that place. The user did not object.

### Built the same day

- Card: one sentence ("Turn a screenshot into an action.") and one button. Resume draft stays the second button.
- "Up next": future events, reminders, dated tasks.
  - If nothing is up next, show "Recently saved".
  - If nothing is saved, show nothing.
- Library tiles: All + one per kind, in kind colours. A number shows only when it is above zero. A tap opens the Library with that chip chosen.
- The card stays soft blue.
  - A cobalt card with Peek was drawn as an extra. The user never answered that question, so it is not built.
- The canvas was deleted on the user's request ("remember to delete the artifact when you're done").
- Pictures of the built screen: `~/Desktop/Remnas Home 2026-10-13/`.

## Why

- The headline had grown from "an event or a word" to seven nouns. It repeated intro page 2 word for word.
- "Recent" showed the same three rows as the Library tab. It showed an empty placeholder row for a new user.

## Notes

These are design principles taken from this change. The user did not state them as rules.

- On a screen the user sees often, keep a card to one short sentence. Do not put a list that grows with features into a headline.
- Do not show a section with nothing in it. No "will appear here" placeholder.
- "Up next" touches the middleman rule (see `positioning-and-target-user.md`). It lists only items saved in Remnas. Ask before it grows (overdue tasks, running events, a full agenda).
- The Play Store pictures that show Home (see `play-store-listing.md`) were made before this change.
