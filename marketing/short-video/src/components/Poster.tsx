import React from "react";
import {Img, staticFile} from "remotion";
import {COLORS} from "../theme";
import {PHONE} from "./PhoneFrame";

// The event poster as a phone screenshot. The picture is the onboarding sample that the app draws
// (AndroidSampleScreenshots), so it is the same poster as in the "Analyzing" capture.
// The picture is 9:16 and the screen is narrower, so it is centred on the ink colour of the poster.
// Design size is fixed. To show it smaller, wrap it in a `transform: scale(...)`.
export const POSTER = {width: PHONE.screenWidth, height: PHONE.screenHeight} as const;

export const Poster: React.FC = () => (
  <div
    style={{
      width: POSTER.width,
      height: POSTER.height,
      background: COLORS.ink,
      display: "flex",
      alignItems: "center",
      overflow: "hidden",
    }}
  >
    <Img src={staticFile("sample-event.png")} style={{width: POSTER.width, display: "block"}} />
  </div>
);
