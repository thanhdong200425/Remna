import React from "react";
import {AbsoluteFill, Easing, interpolate, spring, useCurrentFrame, useVideoConfig} from "remotion";
import {useCopy} from "../audience";
import {Caption} from "../components/Caption";
import {Gallery, LIFT, PILE_FINAL_TIME, posterFocusScroll} from "../components/Gallery";
import {PhoneFrame, PHONE} from "../components/PhoneFrame";
import {Poster, POSTER} from "../components/Poster";

export const LIFT_START = 10;

// A grey poster card, lifted out of the grid. Scene 4 starts from this same pose.
export const LiftedPoster: React.FC<{q: number; grey: number; rotate: number}> = ({q, grey, rotate}) => {
  const cx = LIFT.fromCenter.x + (LIFT.toCenter.x - LIFT.fromCenter.x) * q;
  const cy = LIFT.fromCenter.y + (LIFT.toCenter.y - LIFT.fromCenter.y) * q;
  const s = LIFT.fromScale + (LIFT.toScale - LIFT.fromScale) * q;
  return (
    <div
      style={{
        position: "absolute",
        left: 0,
        top: 0,
        width: POSTER.width,
        height: POSTER.height,
        transform: `translate(${cx - PHONE.screenWidth / 2}px, ${cy - PHONE.screenHeight / 2}px) scale(${s}) rotate(${rotate}deg)`,
        transformOrigin: "50% 50%",
        borderRadius: 44,
        overflow: "hidden",
        boxShadow: "0 30px 90px rgba(20,26,38,0.45)",
        filter: `grayscale(${grey}) brightness(1.03)`,
        zIndex: 8,
      }}
    >
      <Poster />
    </div>
  );
};

// Scene 3: the grid fades, we scroll back to the poster and it is grey. The caption says the event is over.
export const ScenePain: React.FC = () => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();
  const {captions} = useCopy();

  const scrollProgress = interpolate(frame, [0, 10], [0, 1], {
    extrapolateRight: "clamp",
    easing: Easing.inOut(Easing.cubic),
  });
  const scrollY = posterFocusScroll() * scrollProgress;
  const blur = 5 * Math.sin(scrollProgress * Math.PI);
  const dim = interpolate(frame, [4, 16], [0, 0.72], {extrapolateLeft: "clamp", extrapolateRight: "clamp"});
  const q = spring({frame: frame - LIFT_START, fps, config: {damping: 16, stiffness: 150}, durationInFrames: 18});
  const lifted = frame >= LIFT_START;
  const greyProgress = interpolate(frame, [LIFT_START - 6, LIFT_START + 6], [0, 1], {
    extrapolateLeft: "clamp",
    extrapolateRight: "clamp",
  });

  return (
    <AbsoluteFill>
      <Caption parts={captions.pain} fontSize={80} />
      <PhoneFrame statusTone="dark">
        <Gallery
          t={PILE_FINAL_TIME}
          scrollY={scrollY}
          dim={dim}
          hidePoster={lifted}
          posterGrey={greyProgress}
          blur={blur}
        />
        {lifted ? <LiftedPoster q={q} grey={1} rotate={(1 - q) * -5} /> : null}
      </PhoneFrame>
    </AbsoluteFill>
  );
};
