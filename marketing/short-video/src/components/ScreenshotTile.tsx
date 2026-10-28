import React from "react";
import {random} from "remotion";
import {COLORS} from "../theme";

// A synthetic screenshot thumbnail (chat, receipt, map, text, code). The same seed gives the same tile.
const PALETTES = [
  ["#DCE3EC", "#B9C6D8"],
  ["#E8E3D6", "#CDBFA4"],
  ["#DAE6E2", "#A9C2BB"],
  ["#EADDDD", "#CFB1B1"],
  ["#DADFEE", "#AEB9DB"],
  ["#EFE9D8", "#D6C998"],
];

type Props = {seed: string; width: number; height: number};

export const ScreenshotTile: React.FC<Props> = ({seed, width, height}) => {
  const r = (name: string): number => random(`${seed}-${name}`);
  const kind = Math.floor(r("kind") * 5);
  const [light, strong] = PALETTES[Math.floor(r("palette") * PALETTES.length)];
  const pad = width * 0.1;

  const content: React.ReactNode = (() => {
    if (kind === 0) {
      // Chat bubbles
      return Array.from({length: 6}, (_, i) => {
        const mine = r(`m${i}`) > 0.5;
        return (
          <div
            key={i}
            style={{
              position: "absolute",
              top: height * 0.12 + i * height * 0.135,
              [mine ? "right" : "left"]: pad,
              width: width * (0.35 + r(`w${i}`) * 0.35),
              height: height * 0.085,
              borderRadius: width * 0.07,
              background: mine ? strong : "#FFFFFF",
            }}
          />
        );
      });
    }
    if (kind === 1) {
      // Receipt
      return (
        <div
          style={{
            position: "absolute",
            left: pad,
            right: pad,
            top: height * 0.08,
            bottom: height * 0.08,
            background: "#FBFAF6",
            borderRadius: 3,
          }}
        >
          <div style={{margin: "12% 18% 0", height: height * 0.03, background: strong, opacity: 0.7}} />
          {Array.from({length: 7}, (_, i) => (
            <div
              key={i}
              style={{
                margin: `${height * 0.03}px 12% 0`,
                height: height * 0.016,
                width: `${50 + r(`l${i}`) * 38}%`,
                background: "#B8BEC8",
              }}
            />
          ))}
          <div style={{margin: `${height * 0.06}px 12% 0`, height: height * 0.04, background: strong}} />
        </div>
      );
    }
    if (kind === 2) {
      // Map
      return (
        <>
          {[0.2, 0.45, 0.7].map((t, i) => (
            <div
              key={i}
              style={{
                position: "absolute",
                left: -width * 0.2,
                width: width * 1.4,
                top: height * (t + r(`rd${i}`) * 0.1),
                height: height * 0.035,
                background: "#FFFFFF",
                transform: `rotate(${-30 + i * 28 + r(`ra${i}`) * 20}deg)`,
              }}
            />
          ))}
          <div
            style={{
              position: "absolute",
              left: width * (0.35 + r("px") * 0.3),
              top: height * (0.35 + r("py") * 0.2),
              width: width * 0.2,
              height: width * 0.2,
              borderRadius: "50% 50% 50% 0",
              transform: "rotate(-45deg)",
              background: "#B5675C",
            }}
          />
        </>
      );
    }
    if (kind === 3) {
      // Text block
      return (
        <div style={{position: "absolute", left: pad, right: pad, top: height * 0.1}}>
          <div style={{height: height * 0.05, width: "55%", background: COLORS.muted, opacity: 0.55, marginBottom: height * 0.05}} />
          {Array.from({length: 10}, (_, i) => (
            <div
              key={i}
              style={{
                height: height * 0.018,
                width: `${i % 4 === 3 ? 45 : 70 + r(`t${i}`) * 30}%`,
                background: "#8F99AA",
                opacity: 0.65,
                marginBottom: height * 0.03,
              }}
            />
          ))}
        </div>
      );
    }
    // Code / QR-like blocks
    const cell = (width - pad * 2) / 7;
    return (
      <div style={{position: "absolute", left: pad, top: height * 0.22, width: width - pad * 2}}>
        {Array.from({length: 49}, (_, i) => (
          <div
            key={i}
            style={{
              position: "absolute",
              left: (i % 7) * cell,
              top: Math.floor(i / 7) * cell,
              width: cell * 0.86,
              height: cell * 0.86,
              background: r(`q${i}`) > 0.45 ? COLORS.heading : "transparent",
              opacity: 0.7,
            }}
          />
        ))}
      </div>
    );
  })();

  return (
    <div
      style={{
        width,
        height,
        background: light,
        position: "relative",
        overflow: "hidden",
        borderRadius: 6,
      }}
    >
      <div style={{position: "absolute", left: 0, right: 0, top: 0, height: height * 0.045, background: "rgba(20,26,38,0.08)"}} />
      {content}
    </div>
  );
};
