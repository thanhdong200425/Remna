import React from "react";
import {AbsoluteFill, Easing, interpolate, spring, useCurrentFrame, useVideoConfig} from "remotion";
import {useCopy} from "../audience";
import {COUNTER} from "../copy";
import {Caption} from "../components/Caption";
import {Gallery} from "../components/Gallery";
import {PhoneFrame} from "../components/PhoneFrame";
import {COLORS, FONT_HEAD} from "../theme";

const NOTE_AT = 66; // frame when the second caption starts

// Scene 2: a camera roll fills with screenshots. The counter goes from 12 to 1,248.
export const ScenePile: React.FC = () => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();
  const {captions} = useCopy();

  const count = Math.round(
    interpolate(frame, [2, 52], [COUNTER.from, COUNTER.to], {
      extrapolateLeft: "clamp",
      extrapolateRight: "clamp",
      easing: Easing.out(Easing.cubic),
    }),
  );
  // The phone gets a small push at the start (a cut) and a small push when the counter ends.
  const punch = spring({frame, fps, config: {damping: 12, stiffness: 220}, durationInFrames: 14});
  const endPunch = spring({frame: frame - 64, fps, config: {damping: 10, stiffness: 240}, durationInFrames: 14});
  const scale = 1.03 - 0.03 * punch + 0.012 * Math.sin(endPunch * Math.PI);

  return (
    <AbsoluteFill>
      {frame < NOTE_AT ? (
        <Caption key="count" fontSize={72}>
          <div
            style={{
              fontFamily: FONT_HEAD,
              fontWeight: 800,
              fontSize: 168,
              lineHeight: 1,
              letterSpacing: "-0.05em",
              color: COLORS.primaryInk,
              fontVariantNumeric: "tabular-nums",
            }}
          >
            {count.toLocaleString("en-US")}
          </div>
          <div style={{marginTop: 6}}>{captions.pileCounterLabel}</div>
        </Caption>
      ) : (
        <Caption key="note" parts={captions.pileNote} fontSize={80} />
      )}
      <PhoneFrame scale={scale} statusTone="dark">
        <Gallery t={frame} />
      </PhoneFrame>
    </AbsoluteFill>
  );
};
