import {loadFont as loadDmMono} from "@remotion/google-fonts/DMMono";
import {loadFont as loadDmSans} from "@remotion/google-fonts/DMSans";
import {loadFont as loadManrope} from "@remotion/google-fonts/Manrope";

// Fonts: the landing page (landing/src/landing-page.css) loads Manrope (headings),
// DM Sans (body text) and DM Mono (small labels) from Google Fonts. We load the same fonts.
const manrope = loadManrope("normal", {weights: ["600", "700", "800"], subsets: ["latin"]});
const dmSans = loadDmSans("normal", {weights: ["400", "500", "600", "700"], subsets: ["latin"]});
const dmMono = loadDmMono("normal", {weights: ["400", "500"], subsets: ["latin"]});

export const FONT_HEAD = manrope.fontFamily;
export const FONT_BODY = dmSans.fontFamily;
export const FONT_MONO = dmMono.fontFamily;

export const VIDEO = {
  width: 1080,
  height: 1920,
  fps: 30,
  durationInFrames: 510,
} as const;

// TikTok and Reels put buttons in these areas. Keep captions and important UI out of them.
export const SAFE = {
  top: 220,
  bottom: 420,
  right: 160,
  // The area where content may live.
  contentLeft: 160,
  contentRight: VIDEO.width - 160, // 920
  contentTop: 220,
  contentBottom: VIDEO.height - 420, // 1500
} as const;

export const COLORS = {
  // Android "Harbor Blue" palette (android/.../designsystem/theme/RemnaColors.kt).
  background: "#F3F5F8",
  backgroundSoft: "#E9EFF9",
  card: "#FFFFFF",
  surfaceTonal: "#E3E8F0",
  fieldFill: "#FAFBFD",
  heading: "#141A26",
  body: "#384152",
  muted: "#5A6474",
  iconMuted: "#8F99AA",
  primary: "#3B68AE",
  primaryInk: "#2C5293",
  primarySoft: "#E9EFF9",
  onPrimarySoft: "#13294D",
  success: "#0F4C52",
  successSoft: "#D5EDEF",
  outline: "#C8CFDB",
  divider: "#EAEEF3",
  // Accent from the landing page (--amber). Used for the caption marker only.
  amber: "#D98A2B",
  // Event poster colors from the landing page hero (.calendar-card).
  posterBg: "#F7E9D3",
  posterInk: "#2B2B25",
  posterKicker: "#B46C25",
  posterBlob: "#F0D5A9",
  // Phone body.
  phoneBody: "#141A26",
} as const;

export const RADIUS = {
  // Android RemnaDimens: Card 22dp, Hero 28dp.
  card: 22,
  hero: 28,
} as const;
