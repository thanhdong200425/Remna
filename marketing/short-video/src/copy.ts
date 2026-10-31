// All text of the video is in this file. Edit the text here.

// A caption is a list of parts. A plain string is normal text.
// {mark: "text"} gets the lime marker under it.
export type CaptionPart = string | {mark: string};

export const CAPTIONS = {
  hook: ["POV: you screenshot it so you ", {mark: '"won\'t forget"'}],
  pileCounterLabel: "screenshots",
  pileNote: [{mark: "Most never"}, " opened again"],
  // The poster says Saturday, October 24.
  pain: ["The meetup was ", {mark: "last Saturday."}],
  fix: ["Next time, share it to ", {mark: "Remnas."}],
  fixReview: ["Check the draft. ", {mark: "Tap once."}],
  fixSaved: ["Saved to ", {mark: "your calendar."}],
  kindsLead: "Not just events.",
} satisfies Record<string, CaptionPart[] | string>;

// The number that counts up in scene 2.
export const COUNTER = {from: 12, to: 1248} as const;

// The kinds of scene 5, in order. `screen` is a file in public/screens, `sticker` in public/stickers.
// The labels are the kind names of the app.
export const KINDS = [
  {label: "Words", screen: "review-word", sticker: "word"},
  {label: "Places", screen: "review-place", sticker: "place"},
  {label: "Tasks", screen: "review-task", sticker: "task"},
  {label: "Notes", screen: "review-note", sticker: "note"},
] as const;

// UI strings that the video draws itself. The app screens are real captures (public/screens).
export const UI = {
  galleryTitle: "Screenshots",
  // The other apps in the drawn share sheet. The last one is Remnas, with the label of its share
  // target (android/app/src/main/res/values/strings.xml, share_target_label).
  shareApps: ["Messages", "Mail", "Notes", "Save to Remnas"],
} as const;

export const END_CARD = {
  headline: "Stop losing your screenshots.",
  // No numbers: the scan limits are not final. The same words as the Play Store listing.
  plan: "Free to start · Remnas Pro for more scans",
  // Google asks for this line next to the badge where space allows.
  legal: "Google Play and the Google Play logo are trademarks of Google LLC.",
} as const;
