import {loadFont as loadDmSans} from "@remotion/google-fonts/DMSans";
import {loadFont as loadManrope} from "@remotion/google-fonts/Manrope";

// Fonts: the landing page (landing/src/landing-page.css) and the Play Store images load Manrope
// (headings) and DM Sans (body text) from Google Fonts. We load the same fonts.
const manrope = loadManrope("normal", {weights: ["600", "700", "800"], subsets: ["latin"]});
const dmSans = loadDmSans("normal", {weights: ["400", "500", "600", "700"], subsets: ["latin"]});

export const FONT_HEAD = manrope.fontFamily;
export const FONT_BODY = dmSans.fontFamily;

export const VIDEO = {
  width: 1080,
  height: 1920,
  fps: 30,
  durationInFrames: 675,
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
  // Brand colours of the app icon, the splash, the paywall and the Play Store images
  // (android/app/src/main/res/values/colors.xml). cobaltDark is from the Play Store images.
  cobalt: "#2B4BFF",
  cobaltDark: "#1F39D6",
  ink: "#0B1340",
  lime: "#C8F23A",
  white: "#FFFFFF",
  // Inside the phone: the background of the app screens and the share sheet.
  screen: "#F3F5F8",
  card: "#FFFFFF",
  heading: "#141A26",
  muted: "#5A6474",
  outline: "#C8CFDB",
  // The phone body, the same as the frame of the Play Store images.
  phoneBody: "#0D101B",
} as const;
