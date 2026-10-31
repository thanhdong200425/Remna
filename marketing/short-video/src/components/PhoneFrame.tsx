import React from "react";
import {COLORS, FONT_BODY, VIDEO} from "../theme";

// A phone, centered on the canvas. Outer size 448 x 966 (screen 424 x 942).
// The screen has the ratio of the app captures (412 x 915 dp), so a capture fills it exactly.
// The bottom edge is at y = 1481. With the small zoom effects it stays inside the safe area (limit 1500).
export const PHONE = {
  width: 448,
  height: 966,
  bezel: 12,
  screenWidth: 424,
  screenHeight: 942,
  left: (VIDEO.width - 448) / 2, // 316
  top: 515,
  outerRadius: 58,
  screenRadius: 46,
} as const;

export type StatusTone = "light" | "dark" | "none";

const StatusBar: React.FC<{tone: StatusTone}> = ({tone}) => {
  if (tone === "none") {
    return null;
  }
  const color = tone === "light" ? "#FFFFFF" : COLORS.heading;
  return (
    <div
      style={{
        position: "absolute",
        left: 0,
        right: 0,
        top: 0,
        height: 44,
        display: "flex",
        alignItems: "center",
        justifyContent: "space-between",
        padding: "0 30px 0 30px",
        color,
        fontFamily: FONT_BODY,
        fontWeight: 600,
        fontSize: 17,
        zIndex: 30,
      }}
    >
      <span>9:41</span>
      <span style={{display: "flex", alignItems: "center", gap: 6, transform: "scale(0.8)", transformOrigin: "100% 50%"}}>
        <svg width="22" height="16" viewBox="0 0 22 16" fill={color}>
          <rect x="0" y="10" width="4" height="6" rx="1" />
          <rect x="6" y="6" width="4" height="10" rx="1" />
          <rect x="12" y="3" width="4" height="13" rx="1" />
          <rect x="18" y="0" width="4" height="16" rx="1" />
        </svg>
        <svg width="34" height="16" viewBox="0 0 34 16" fill="none">
          <rect x="1" y="1" width="28" height="14" rx="4" stroke={color} strokeWidth="2" />
          <rect x="4" y="4" width="17" height="8" rx="2" fill={color} />
          <rect x="30.5" y="5.5" width="3" height="5" rx="1.5" fill={color} />
        </svg>
      </span>
    </div>
  );
};

export const PhoneFrame: React.FC<{
  children: React.ReactNode;
  statusTone?: StatusTone;
  scale?: number;
  translateY?: number;
  opacity?: number;
  showGestureBar?: boolean;
  gestureTone?: "light" | "dark";
}> = ({
  children,
  statusTone = "light",
  scale = 1,
  translateY = 0,
  opacity = 1,
  showGestureBar = true,
  gestureTone = "dark",
}) => (
  <div
    style={{
      position: "absolute",
      left: PHONE.left,
      top: PHONE.top,
      width: PHONE.width,
      height: PHONE.height,
      borderRadius: PHONE.outerRadius,
      background: COLORS.phoneBody,
      boxShadow: "0 40px 90px rgba(5, 10, 40, 0.45), 0 0 0 2px #3B4257 inset",
      transform: `translateY(${translateY}px) scale(${scale})`,
      transformOrigin: "50% 50%",
      opacity,
    }}
  >
    <div
      style={{
        position: "absolute",
        left: PHONE.bezel,
        top: PHONE.bezel,
        width: PHONE.screenWidth,
        height: PHONE.screenHeight,
        borderRadius: PHONE.screenRadius,
        overflow: "hidden",
        background: COLORS.screen,
      }}
    >
      {children}
      <StatusBar tone={statusTone} />
      {showGestureBar ? (
        <div
          style={{
            position: "absolute",
            bottom: 10,
            left: "50%",
            width: 130,
            height: 5,
            marginLeft: -65,
            borderRadius: 3,
            background: gestureTone === "dark" ? "rgba(20,26,38,0.55)" : "rgba(255,255,255,0.8)",
            zIndex: 40,
          }}
        />
      ) : null}
      {/* Camera hole */}
      <div
        style={{
          position: "absolute",
          top: 13,
          left: "50%",
          width: 17,
          height: 17,
          marginLeft: -8.5,
          borderRadius: "50%",
          background: "#05070B",
          zIndex: 41,
        }}
      />
    </div>
  </div>
);
