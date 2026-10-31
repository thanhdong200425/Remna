import React from "react";
import {Img, staticFile} from "remotion";
import {PHONE} from "./PhoneFrame";

// A real screen of the app. The files in public/screens are captures of the app code with
// made-up data (412 x 915 dp at 3x), so they fill the phone screen exactly.
export type ScreenName =
  | "analyzing"
  | "review-event"
  | "saved-event"
  | "review-word"
  | "review-place"
  | "review-task"
  | "review-note";

export const AppScreen: React.FC<{name: ScreenName}> = ({name}) => (
  <Img
    src={staticFile(`screens/${name}.png`)}
    style={{position: "absolute", inset: 0, width: PHONE.screenWidth, height: PHONE.screenHeight, display: "block"}}
  />
);

// The "Create event" button of review-event.png, as a share of the screen size, measured on the capture.
export const CREATE_EVENT_TAP = {
  x: PHONE.screenWidth * 0.672,
  y: PHONE.screenHeight * 0.927,
} as const;

// Moves a screen in from the right, the way Android opens the next screen. 0 = outside, 1 = in place.
export const slideIn = (p: number): React.CSSProperties => ({
  position: "absolute",
  inset: 0,
  transform: `translateX(${(1 - p) * PHONE.screenWidth}px)`,
  boxShadow: p < 1 ? "-12px 0 30px rgba(20,26,38,0.18)" : undefined,
});
