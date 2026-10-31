import React from "react";
import {AbsoluteFill, useCurrentFrame} from "remotion";
import {COLORS, VIDEO} from "../theme";

// Cobalt background with a few soft darker circles, like the Play Store images.
// The motion repeats every video length, so the last frame matches frame 0 and the video loops.
export const Background: React.FC = () => {
  const frame = useCurrentFrame();
  const angle = (frame / VIDEO.durationInFrames) * Math.PI * 2;
  const circles = [
    {x: 80, y: 420, r: 360, phase: 0},
    {x: 1000, y: 1250, r: 470, phase: 2},
    {x: 260, y: 1780, r: 300, phase: 4},
  ];
  return (
    <AbsoluteFill style={{background: COLORS.cobalt}}>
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
              background: COLORS.cobaltDark,
              opacity: 0.55,
            }}
          />
        );
      })}
    </AbsoluteFill>
  );
};
