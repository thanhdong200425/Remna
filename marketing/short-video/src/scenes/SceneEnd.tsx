import React from "react";
import {AbsoluteFill, Freeze, Img, interpolate, spring, staticFile, useCurrentFrame, useVideoConfig} from "remotion";
import {END_CARD} from "../copy";
import {RemnaIcon} from "../components/AppIcons";
import {COLORS, FONT_BODY, FONT_HEAD, SAFE} from "../theme";
import {LOOP_FRAMES, SCENES} from "../timing";
import {SceneHook} from "./SceneHook";

const smooth = (x: number): number => x * x * (3 - 2 * x);

// The official badge is 646 x 250 with clear space around the black badge. The clear space stays:
// Google asks for it, so this width is the width of the file, not of the black part.
const BADGE_WIDTH = 560;

// Scene 6: end card with the Google Play badge. In the last frames the scene-1 poster comes back
// behind the end card (for the loop).
export const SceneEnd: React.FC = () => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();

  const pop = (delay: number) =>
    spring({frame: frame - delay, fps, config: {damping: 14, stiffness: 170}, durationInFrames: 18});

  // Loop: 0 before the last frames, 1 on the last frame.
  const last = SCENES.end.duration - 1;
  const loop = smooth(interpolate(frame, [last - (LOOP_FRAMES - 1), last], [0, 1], {extrapolateLeft: "clamp", extrapolateRight: "clamp"}));

  const bob = Math.sin(frame / 9) * 6;
  const pulse = 1 + Math.sin(frame / 6) * 0.02;

  const iconP = pop(0);
  const nameP = pop(5);
  const headP = pop(10);
  const badgeP = pop(18);
  const smallP = pop(24);

  const item = (p: number): React.CSSProperties => ({
    opacity: Math.min(1, p * 1.5),
    transform: `translateY(${(1 - p) * 50}px) scale(${0.92 + 0.08 * p})`,
  });

  return (
    <AbsoluteFill>
      {loop > 0 ? (
        <div style={{position: "absolute", inset: 0, opacity: loop}}>
          <Freeze frame={0}>
            <SceneHook />
          </Freeze>
        </div>
      ) : null}
      <div
        style={{
          position: "absolute",
          left: SAFE.contentLeft - 20,
          width: SAFE.contentRight - SAFE.contentLeft + 20,
          top: SAFE.contentTop,
          height: SAFE.contentBottom - SAFE.contentTop,
          display: "flex",
          flexDirection: "column",
          alignItems: "center",
          justifyContent: "center",
          textAlign: "center",
          opacity: Math.max(0, 1 - loop * 1.25),
          filter: loop > 0 ? `blur(${loop * 14}px)` : undefined,
        }}
      >
        <div style={{...item(iconP), transform: `translateY(${(1 - iconP) * 50 + bob}px) scale(${0.6 + 0.4 * iconP})`}}>
          <RemnaIcon size={190} ring={6} />
        </div>
        <Img
          src={staticFile("wordmark-white.svg")}
          style={{...item(nameP), marginTop: 46, height: 52}}
        />
        <div
          style={{
            ...item(headP),
            marginTop: 44,
            fontFamily: FONT_HEAD,
            fontWeight: 800,
            fontSize: 88,
            lineHeight: 1.04,
            letterSpacing: "-0.04em",
            color: COLORS.white,
            textWrap: "balance",
          }}
        >
          {END_CARD.headline}
        </div>
        <Img
          src={staticFile("google-play-badge.png")}
          style={{
            ...item(badgeP),
            marginTop: 26,
            width: BADGE_WIDTH,
            transform: `${item(badgeP).transform} scale(${pulse})`,
          }}
        />
        <div
          style={{
            ...item(smallP),
            marginTop: 6,
            fontFamily: FONT_BODY,
            fontWeight: 600,
            fontSize: 38,
            color: COLORS.lime,
          }}
        >
          {END_CARD.plan}
        </div>
        <div
          style={{
            ...item(smallP),
            marginTop: 34,
            fontFamily: FONT_BODY,
            fontWeight: 500,
            fontSize: 20,
            color: "rgba(255,255,255,0.7)",
          }}
        >
          {END_CARD.legal}
        </div>
      </div>
    </AbsoluteFill>
  );
};
