import React from "react";
import {AbsoluteFill, Freeze, interpolate, spring, useCurrentFrame, useVideoConfig} from "remotion";
import {useCopy} from "../audience";
import {END_CARD} from "../copy";
import {RemnaIcon} from "../components/AppIcons";
import {COLORS, FONT_BODY, FONT_HEAD, SAFE} from "../theme";
import {LOOP_FRAMES, SCENES} from "../timing";
import {SceneHook} from "./SceneHook";

const smooth = (x: number): number => x * x * (3 - 2 * x);

// Scene 5: end card. In the last frames the scene-1 poster comes back behind the end card (for the loop).
export const SceneEnd: React.FC = () => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();
  const {endHeadline} = useCopy();

  const pop = (delay: number) =>
    spring({frame: frame - delay, fps, config: {damping: 14, stiffness: 170}, durationInFrames: 18});

  // Loop: 0 before the last frames, 1 on the last frame.
  const last = SCENES.end.duration - 1;
  const loop = smooth(interpolate(frame, [last - (LOOP_FRAMES - 1), last], [0, 1], {extrapolateLeft: "clamp", extrapolateRight: "clamp"}));

  const bob = Math.sin(frame / 9) * 6;
  const pulse = 1 + Math.sin(frame / 6) * 0.025;

  const iconP = pop(0);
  const nameP = pop(5);
  const headP = pop(10);
  const waitP = pop(18);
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
          <RemnaIcon size={230} />
        </div>
        <div
          style={{
            ...item(nameP),
            marginTop: 30,
            fontFamily: FONT_HEAD,
            fontWeight: 800,
            fontSize: 96,
            letterSpacing: "-0.05em",
            color: COLORS.primaryInk,
            lineHeight: 1,
          }}
        >
          {END_CARD.appName}
        </div>
        <div
          style={{
            ...item(headP),
            marginTop: 44,
            fontFamily: FONT_HEAD,
            fontWeight: 800,
            fontSize: 92,
            lineHeight: 1.04,
            letterSpacing: "-0.04em",
            color: COLORS.heading,
            textWrap: "balance",
          }}
        >
          {endHeadline}
        </div>
        <div
          style={{
            ...item(waitP),
            marginTop: 54,
            transform: `${item(waitP).transform} scale(${pulse})`,
            padding: "22px 40px",
            borderRadius: 60,
            background: COLORS.primary,
            color: "#FFFFFF",
            fontFamily: FONT_BODY,
            fontWeight: 700,
            fontSize: 48,
            letterSpacing: "-0.01em",
            boxShadow: "0 18px 40px rgba(59,104,174,0.35)",
          }}
        >
          {END_CARD.waitlist}
        </div>
        <div
          style={{
            ...item(smallP),
            marginTop: 38,
            fontFamily: FONT_BODY,
            fontWeight: 600,
            fontSize: 44,
            color: COLORS.muted,
          }}
        >
          {END_CARD.platform}
        </div>
      </div>
    </AbsoluteFill>
  );
};
