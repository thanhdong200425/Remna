import React from "react";
import {spring, useCurrentFrame, useVideoConfig} from "remotion";
import type {CaptionPart} from "../copy";
import {COLORS, FONT_HEAD, SAFE} from "../theme";

// The caption zone sits above the phone, inside the safe area (y 220 - 505).
export const CAPTION_ZONE = {top: SAFE.contentTop + 5, height: 280} as const;

// The marked words are lime, like the accent words of the Play Store images.
const markStyle: React.CSSProperties = {color: COLORS.lime};

export const CaptionText: React.FC<{parts: CaptionPart[]}> = ({parts}) => (
  <>
    {parts.map((part, i) =>
      typeof part === "string" ? (
        <React.Fragment key={i}>{part}</React.Fragment>
      ) : (
        <span key={i} style={markStyle}>
          {part.mark}
        </span>
      ),
    )}
  </>
);

// Large bold caption. It pops in with a spring unless `instant` is true (frame 0 must be complete).
// `startFrame` is the scene frame where the pop starts, for a caption that changes inside a scene.
export const Caption: React.FC<{
  parts?: CaptionPart[];
  children?: React.ReactNode;
  instant?: boolean;
  fontSize?: number;
  startFrame?: number;
}> = ({parts, children, instant = false, fontSize = 72, startFrame = 0}) => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();
  const p = instant ? 1 : spring({frame: frame - startFrame, fps, config: {damping: 16, stiffness: 190}, durationInFrames: 14});
  const opacity = instant ? 1 : Math.min(1, p * 1.6);
  return (
    <div
      style={{
        position: "absolute",
        left: SAFE.contentLeft - 20,
        width: SAFE.contentRight - SAFE.contentLeft + 20,
        top: CAPTION_ZONE.top,
        height: CAPTION_ZONE.height,
        display: "flex",
        alignItems: "center",
        justifyContent: "center",
        textAlign: "center",
        fontFamily: FONT_HEAD,
        fontWeight: 800,
        fontSize,
        lineHeight: 1.1,
        letterSpacing: "-0.035em",
        color: COLORS.white,
        textWrap: "balance",
        opacity,
        transform: `translateY(${(1 - p) * 34}px) scale(${0.94 + 0.06 * p})`,
      }}
    >
      <div style={{width: "100%"}}>{parts ? <CaptionText parts={parts} /> : children}</div>
    </div>
  );
};
