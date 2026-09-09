/**
 * Indigo palette. `background` sits a clear step below `card` so surfaces read
 * as separate layers; fields inside a card use `fieldFill`, which stays lighter
 * than the page so a field never reads as a card of its own.
 */
export const colors = {
  background: "#E9ECF6",
  card: "#FFFFFF",
  surfaceTonal: "#DDE1EF",
  fieldFill: "#F2F4FB",
  heading: "#1A1C22",
  body: "#3E4149",
  muted: "#63666E",
  iconMuted: "#9A9DA8",
  primary: "#40468F",
  primaryInk: "#2B3273",
  primarySoft: "#DEE1FF",
  onPrimarySoft: "#131A45",
  error: "#B3261E",
  errorSoft: "#F9DEDC",
  success: "#0F4C52",
  successSoft: "#D5EDEF",
  warning: "#7A5900",
  warningSoft: "#FFF0C2",
  warningRing: "#C79A00",
  warningFill: "#FFF9E8",
  outline: "#C6CAD9",
  divider: "#EDEFF6",
} as const;

export const spacing = {
  small: 8,
  medium: 16,
  large: 24,
  xlarge: 32,
} as const;

export const radii = {
  field: 14,
  card: 22,
  hero: 28,
  pill: 999,
} as const;

/** Every button is a full-round capsule; 52 is the primary height. */
export const controlHeight = {
  primary: 52,
  secondary: 46,
  chip: 44,
  chipSmall: 38,
} as const;

export const shadows = {
  card: {
    boxShadow: "0 2px 10px rgba(19, 22, 40, 0.06)",
  },
  chip: {
    boxShadow: "0 1px 3px rgba(19, 22, 40, 0.12)",
  },
  floating: {
    boxShadow: "0 10px 30px rgba(19, 22, 40, 0.16)",
  },
  fab: {
    boxShadow: "0 6px 16px rgba(64, 70, 143, 0.38)",
  },
} as const;
