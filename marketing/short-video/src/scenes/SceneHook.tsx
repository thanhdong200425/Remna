import React from "react";
import {AbsoluteFill, Easing, interpolate, spring, useCurrentFrame, useVideoConfig} from "remotion";
import {useCopy} from "../audience";
import {Caption} from "../components/Caption";
import {PhoneFrame, PHONE} from "../components/PhoneFrame";
import {Poster} from "../components/Poster";

export const FLASH_FRAME = 36; // 1.2 s

// Scene 1: the poster is on the screen. At 1.2 s the screen flashes and shrinks to a screenshot thumbnail.
// This scene is also used at the end of the video (for the loop), so frame 0 has the same look.
export const SceneHook: React.FC = () => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();
  const {captions} = useCopy();

  // Slow breathing, so the first 1.2 s are not still.
  const breathe = interpolate(frame, [0, FLASH_FRAME, 75], [1, 1.02, 1.02], {extrapolateRight: "clamp"});
  const inner = interpolate(frame, [0, 75], [1, 1.04], {extrapolateRight: "clamp"});

  const flash = interpolate(frame, [FLASH_FRAME - 2, FLASH_FRAME, FLASH_FRAME + 12], [0, 0.95, 0], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
    easing: Easing.out(Easing.quad),
  });
  const shrink = spring({
    frame: frame - (FLASH_FRAME + 2),
    fps,
    config: {damping: 15, stiffness: 160},
    durationInFrames: 20,
  });
  const thumbScale = 1 - 0.7 * shrink;
  const afterShot = frame >= FLASH_FRAME;

  return (
    <AbsoluteFill>
      <Caption parts={captions.hook} instant />
      <PhoneFrame scale={breathe} statusTone="dark">
        {/* The live screen under the thumbnail */}
        <div style={{position: "absolute", inset: 0, transform: `scale(${inner})`, transformOrigin: "50% 40%"}}>
          <Poster />
        </div>
        {/* The screenshot: it shrinks to the bottom-left corner */}
        {afterShot ? (
          <div
            style={{
              position: "absolute",
              left: 0,
              top: 0,
              width: PHONE.screenWidth,
              height: PHONE.screenHeight,
              transformOrigin: "0% 100%",
              transform: `translate(${28 * shrink}px, ${-70 * shrink}px) scale(${thumbScale})`,
              borderRadius: 70 * shrink,
              overflow: "hidden",
              boxShadow: `0 0 0 ${12 * shrink}px #FFFFFF, 0 ${20 * shrink}px ${60 * shrink}px rgba(0,0,0,0.35)`,
              zIndex: 5,
            }}
          >
            <Poster />
          </div>
        ) : null}
        <div
          style={{
            position: "absolute",
            inset: 0,
            background: "#FFFFFF",
            opacity: flash,
            zIndex: 20,
          }}
        />
      </PhoneFrame>
    </AbsoluteFill>
  );
};
