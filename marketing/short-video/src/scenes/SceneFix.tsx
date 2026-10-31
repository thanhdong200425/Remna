import React from "react";
import {AbsoluteFill, Easing, interpolate, spring, useCurrentFrame, useVideoConfig} from "remotion";
import {CAPTIONS} from "../copy";
import {AppScreen, CREATE_EVENT_TAP, slideIn} from "../components/AppScreen";
import {Caption} from "../components/Caption";
import {Gallery, LIFT, PILE_FINAL_TIME, posterFocusScroll} from "../components/Gallery";
import {PhoneFrame} from "../components/PhoneFrame";
import {Poster, POSTER} from "../components/Poster";
import {REMNA_TAP, ShareSheet} from "../components/ShareSheet";
import {TapRipple} from "../components/TapRipple";
import {COLORS} from "../theme";

// Timeline of this scene, in frames from the scene start.
const T = {
  sheetIn: 20,
  highlight: 36,
  tapRemna: 58,
  open: 64, // the "Analyzing" screen opens
  review: 106, // the event draft comes in
  tapButton: 140,
  saved: 148, // the saved event comes in, with its toast
} as const;

const clamp = {extrapolateLeft: "clamp", extrapolateRight: "clamp"} as const;

// Scene 4: the poster is in color again, then the share sheet, a tap on Remnas, the real
// "Analyzing" screen, the real event draft, a tap on "Create event" and the saved event.
export const SceneFix: React.FC = () => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();

  // The grey card from scene 3 grows to full screen and gets its color back.
  const grow = spring({frame, fps, config: {damping: 15, stiffness: 170}, durationInFrames: 16});
  const grey = interpolate(frame, [0, 12], [1, 0], clamp);
  const posterScale = interpolate(grow, [0, 1], [LIFT.toScale, 1]);
  const radius = interpolate(grow, [0, 1], [44, 0]);

  const sheet = spring({frame: frame - T.sheetIn, fps, config: {damping: 18, stiffness: 170}, durationInFrames: 18});
  const highlight = interpolate(frame, [T.highlight, T.highlight + 6], [0, 1], clamp);
  const pulse = frame < T.highlight ? 0 : ((frame - T.highlight) % 20) / 20;
  const press = interpolate(frame, [T.tapRemna, T.tapRemna + 3, T.tapRemna + 8], [0, 1, 0], clamp);

  const openRadius = interpolate(frame, [T.open, T.open + 16], [0, 1100], {
    ...clamp,
    easing: Easing.in(Easing.quad),
  });
  const appOpen = frame >= T.open;
  const slide = (start: number) =>
    interpolate(frame, [start, start + 12], [0, 1], {...clamp, easing: Easing.out(Easing.cubic)});

  const caption = frame < T.review ? CAPTIONS.fix : frame < T.saved ? CAPTIONS.fixReview : CAPTIONS.fixSaved;
  const captionStart = frame < T.review ? 0 : frame < T.saved ? T.review : T.saved;

  return (
    <AbsoluteFill>
      <Caption key={captionStart} parts={caption} fontSize={76} startFrame={captionStart} />
      <PhoneFrame statusTone={frame < T.open + 10 ? "light" : "dark"} gestureTone={appOpen ? "dark" : "light"}>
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
        {/* zIndex 22: above the share sheet (20), below the app (25), so the opening app covers the ripple. */}
        <div style={{position: "absolute", inset: 0, zIndex: 22, pointerEvents: "none"}}>
          <TapRipple x={REMNA_TAP.x} y={REMNA_TAP.y} startFrame={T.tapRemna} />
        </div>

        {appOpen ? (
          <div
            style={{
              position: "absolute",
              inset: 0,
              zIndex: 25,
              overflow: "hidden",
              clipPath: `circle(${openRadius}px at ${REMNA_TAP.x}px ${REMNA_TAP.y}px)`,
            }}
          >
            <AppScreen name="analyzing" />
            {frame >= T.review ? (
              <div style={slideIn(slide(T.review))}>
                <AppScreen name="review-event" />
              </div>
            ) : null}
            {frame >= T.saved ? (
              <div style={slideIn(slide(T.saved))}>
                <AppScreen name="saved-event" />
              </div>
            ) : null}
          </div>
        ) : null}
        <div style={{position: "absolute", inset: 0, zIndex: 60, pointerEvents: "none"}}>
          <TapRipple x={CREATE_EVENT_TAP.x} y={CREATE_EVENT_TAP.y} startFrame={T.tapButton} color={COLORS.white} />
        </div>
      </PhoneFrame>
    </AbsoluteFill>
  );
};
