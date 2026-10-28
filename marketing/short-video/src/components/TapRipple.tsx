import React from "react";
import {Easing, interpolate, useCurrentFrame} from "remotion";
import {COLORS} from "../theme";

// A tap indicator: a dot that presses in and two rings that grow and fade.
// x and y are the center, in the coordinates of the parent (position: relative).
export const TapRipple: React.FC<{
  x: number;
  y: number;
  startFrame: number;
  color?: string;
  size?: number;
}> = ({x, y, startFrame, color = COLORS.primary, size = 96}) => {
  const local = useCurrentFrame() - startFrame;
  if (local < 0 || local > 26) {
    return null;
  }
  const ease = Easing.out(Easing.cubic);
  const ring = (delay: number) => {
    const p = interpolate(local, [delay, delay + 18], [0, 1], {
      extrapolateLeft: "clamp",
      extrapolateRight: "clamp",
      easing: ease,
    });
    return {scale: 0.4 + p * 1.1, opacity: (1 - p) * 0.75, visible: local >= delay};
  };
  const dotScale = interpolate(local, [0, 4, 14], [0.4, 1, 0.85], {
    extrapolateRight: "clamp",
    extrapolateLeft: "clamp",
  });
  const dotOpacity = interpolate(local, [0, 3, 16, 26], [0, 0.55, 0.45, 0], {
    extrapolateRight: "clamp",
    extrapolateLeft: "clamp",
  });
  const rings = [ring(2), ring(8)];
  return (
    <div
      style={{
        position: "absolute",
        left: x - size / 2,
        top: y - size / 2,
        width: size,
        height: size,
        pointerEvents: "none",
        zIndex: 50,
      }}
    >
      {rings.map((r, i) =>
        r.visible ? (
          <div
            key={i}
            style={{
              position: "absolute",
              inset: 0,
              borderRadius: "50%",
              border: `5px solid ${color}`,
              transform: `scale(${r.scale})`,
              opacity: r.opacity,
            }}
          />
        ) : null,
      )}
      <div
        style={{
          position: "absolute",
          left: size * 0.25,
          top: size * 0.25,
          width: size * 0.5,
          height: size * 0.5,
          borderRadius: "50%",
          background: color,
          opacity: dotOpacity,
          transform: `scale(${dotScale})`,
        }}
      />
    </div>
  );
};
