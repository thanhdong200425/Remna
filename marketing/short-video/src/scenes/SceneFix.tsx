import React from "react";
import {AbsoluteFill, Easing, interpolate, spring, useCurrentFrame, useVideoConfig} from "remotion";
import {useCopy} from "../audience";
import {Caption} from "../components/Caption";
import {Gallery, LIFT, PILE_FINAL_TIME, posterFocusScroll} from "../components/Gallery";
import {PhoneFrame} from "../components/PhoneFrame";
import {Poster, POSTER} from "../components/Poster";
import {BUTTON_TAP, RemnaScreen} from "../components/RemnaScreen";
import {REMNA_TAP, ShareSheet} from "../components/ShareSheet";
import {TapRipple} from "../components/TapRipple";
import {COLORS} from "../theme";

// Timeline of this scene, in frames from the scene start.
const T = {
  sheetIn: 20,
  highlight: 36,
  tapRemna: 58,
  open: 64,
  ready: 64 + 44, // the result card appears
  tapButton: 136,
  added: 144,
} as const;

const clamp = {extrapolateLeft: "clamp", extrapolateRight: "clamp"} as const;

// Scene 4: the poster is in color again, then share sheet, tap on Remna, scan, result card, tap on the button.
export const SceneFix: React.FC = () => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();
  const {captions} = useCopy();

  // The grey card from scene 3 grows to full screen and gets its color back.
  const grow = spring({frame, fps, config: {damping: 15, stiffness: 170}, durationInFrames: 16});
  const grey = interpolate(frame, [0, 12], [1, 0], clamp);
  const posterScale = interpolate(grow, [0, 1], [LIFT.toScale, 1]);
  const radius = interpolate(grow, [0, 1], [44, 0]);

  const sheet = spring({frame: frame - T.sheetIn, fps, config: {damping: 18, stiffness: 170}, durationInFrames: 18});
  const highlight = interpolate(frame, [T.highlight, T.highlight + 6], [0, 1], clamp);
  const pulse = frame < T.highlight ? 0 : ((frame - T.highlight) % 20) / 20;
  const press = interpolate(frame, [T.tapRemna, T.tapRemna + 3, T.tapRemna + 8], [0, 1, 0], clamp);

  const openRadius = interpolate(frame, [T.open, T.open + 16], [0, 1400], {
    ...clamp,
    easing: Easing.in(Easing.quad),
  });
  const appOpen = frame >= T.open;


  return (
    <AbsoluteFill>
      <Caption parts={captions.fix} fontSize={80} />
      <PhoneFrame statusTone={frame > T.sheetIn + 8 && frame < T.open + 10 ? "light" : "dark"} gestureTone={appOpen ? "dark" : "light"}>
        {/* Background grid, the same as the end of scene 3. It is hidden when the poster grows. */}
        <Gallery t={PILE_FINAL_TIME} scrollY={posterFocusScroll()} dim={0.72} hidePoster />
        <div
          style={{
            position: "absolute",
            inset: 0,
            background: COLORS.heading,
            opacity: interpolate(grow, [0.4, 1], [0, 1], clamp),
          }}
        />
        <div
          style={{
            position: "absolute",
            left: 0,
            top: 0,
            width: POSTER.width,
            height: POSTER.height,
            transform: `scale(${posterScale})`,
            transformOrigin: "50% 50%",
            borderRadius: radius,
            overflow: "hidden",
            filter: `grayscale(${grey})`,
            boxShadow: "0 30px 90px rgba(20,26,38,0.4)",
          }}
        >
          <Poster />
        </div>
        <div
          style={{
            position: "absolute",
            inset: 0,
            background: COLORS.heading,
            opacity: 0.45 * sheet * (appOpen ? 0 : 1),
            zIndex: 15,
          }}
        />
        <ShareSheet slide={sheet} highlight={highlight} press={press} pulse={pulse} />
        {/* zIndex 22: above the share sheet (20), below the Remna screen (25), so the opening screen covers the ripple. */}
        <div style={{position: "absolute", inset: 0, zIndex: 22, pointerEvents: "none"}}>
          <TapRipple x={REMNA_TAP.x} y={REMNA_TAP.y} startFrame={T.tapRemna} />
        </div>

        {appOpen ? (
          <div
            style={{
              position: "absolute",
              inset: 0,
              zIndex: 25,
              clipPath: `circle(${openRadius}px at ${REMNA_TAP.x}px ${REMNA_TAP.y}px)`,
            }}
          >
            <RemnaScreen f={frame - T.open} readyAt={T.ready - T.open} addedAt={T.added - T.open} />
          </div>
        ) : null}
        <div style={{position: "absolute", inset: 0, zIndex: 60, pointerEvents: "none"}}>
          <TapRipple x={BUTTON_TAP.x} y={BUTTON_TAP.y} startFrame={T.tapButton} />
        </div>
      </PhoneFrame>
    </AbsoluteFill>
  );
};
