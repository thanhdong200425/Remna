// The seven kinds of thing Remnas makes from a screenshot. The order is the order of the Android
// intro (`IntroKind` in IntroScreen.kt). Every list of kinds on the page uses this order.
//
// The page shows all seven the same way. All seven work in the app since 2026-10-13, and the FAQ
// answer says so.
export const KINDS = [
  "event",
  "word",
  "place",
  "contact",
  "task",
  "reminder",
  "note",
] as const;

export type Kind = (typeof KINDS)[number];

// The kind after `kind`. After the last kind it returns the first one.
export function nextKind(kind: Kind): Kind {
  return KINDS[(KINDS.indexOf(kind) + 1) % KINDS.length];
}
