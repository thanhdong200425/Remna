import React from "react";
import {AbsoluteFill, useCurrentFrame} from "remotion";
import {COLORS, VIDEO} from "../theme";

// Light background with a few thin circles (like the line art in the app icon).
// The motion repeats every 510 frames, so the last frame matches frame 0 and the video loops.
export const Background: React.FC = () => {
  const frame = useCurrentFrame();
  const angle = (frame / VIDEO.durationInFrames) * Math.PI * 2;
  const circles = [
    {x: 120, y: 360, r: 340, phase: 0},
    {x: 960, y: 1200, r: 460, phase: 2},
    {x: 300, y: 1700, r: 280, phase: 4},
  ];
  return (
    <AbsoluteFill
      style={{background: `linear-gradient(180deg, ${COLORS.backgroundSoft} 0%, ${COLORS.background} 55%, #EDF1F6 100%)`}}
    >
      {circles.map((c, i) => {
        const dx = Math.sin(angle + c.phase) * 26;
        const dy = Math.cos(angle * 2 + c.phase) * 22;
        return (
          <div
            key={i}
            style={{
              position: "absolute",
              left: c.x - c.r + dx,
              top: c.y - c.r + dy,
              width: c.r * 2,
              height: c.r * 2,
              borderRadius: "50%",
              border: `3px solid ${COLORS.primary}`,
              opacity: 0.1,
            }}
          />
        );
      })}
      <div
        style={{
          position: "absolute",
          left: 540 - 520,
          top: 1010 - 520,
          width: 1040,
          height: 1040,
          borderRadius: "50%",
          background: `radial-gradient(circle, rgba(59,104,174,0.14) 0%, rgba(59,104,174,0) 68%)`,
        }}
      />
    </AbsoluteFill>
  );
};
