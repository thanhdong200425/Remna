import React from "react";
import {Img, staticFile} from "remotion";
import {FONT_BODY} from "../theme";

// The Remna app icon: the Android launcher background and foreground layers, drawn in a rounded square.
// Android shows only the middle two thirds of each layer, so we zoom in by 1.5.
export const RemnaIcon: React.FC<{size: number}> = ({size}) => (
  <div
    style={{
      width: size,
      height: size,
      borderRadius: size * 0.26,
      overflow: "hidden",
      position: "relative",
      background: "#E4F3FD",
      boxShadow: "0 6px 18px rgba(20, 26, 38, 0.18)",
      flex: "0 0 auto",
    }}
  >
    <Img
      src={staticFile("ic_launcher_background.png")}
      style={{position: "absolute", inset: 0, width: size, height: size, transform: "scale(1.5)"}}
    />
    <Img
      src={staticFile("ic_launcher_foreground.png")}
      style={{position: "absolute", inset: 0, width: size, height: size, transform: "scale(1.5)"}}
    />
  </div>
);

// Generic icons for the other apps in the share sheet. They are drawn here and are not real logos.
const Tile: React.FC<{size: number; bg: string; children: React.ReactNode}> = ({size, bg, children}) => (
  <div
    style={{
      width: size,
      height: size,
      borderRadius: size * 0.26,
      background: bg,
      display: "flex",
      alignItems: "center",
      justifyContent: "center",
      flex: "0 0 auto",
    }}
  >
    {children}
  </div>
);

export const MessagesIcon: React.FC<{size: number}> = ({size}) => (
  <Tile size={size} bg="#5E7C8F">
    <svg width={size * 0.58} height={size * 0.58} viewBox="0 0 24 24" fill="none">
      <rect x="3.5" y="4.5" width="17" height="12" rx="4" fill="#FFFFFF" />
      <path d="M8 15.5v4l4-4" fill="#FFFFFF" />
    </svg>
  </Tile>
);

export const MailIcon: React.FC<{size: number}> = ({size}) => (
  <Tile size={size} bg="#C9795F">
    <svg width={size * 0.6} height={size * 0.6} viewBox="0 0 24 24" fill="none">
      <rect x="3" y="5.5" width="18" height="13" rx="2.5" fill="#FFFFFF" />
      <path d="M4.5 8l7.5 5.2L19.5 8" stroke="#C9795F" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  </Tile>
);

export const NotesIcon: React.FC<{size: number}> = ({size}) => (
  <Tile size={size} bg="#E2B84F">
    <svg width={size * 0.58} height={size * 0.58} viewBox="0 0 24 24" fill="none">
      <rect x="4.5" y="3.5" width="15" height="17" rx="2.5" fill="#FFFFFF" />
      <path d="M8 9h8M8 12.5h8M8 16h5" stroke="#B88A1E" strokeWidth="1.7" strokeLinecap="round" />
    </svg>
  </Tile>
);

export const AppLabel: React.FC<{children: React.ReactNode; color: string; weight?: number}> = ({
  children,
  color,
  weight = 500,
}) => (
  <div style={{fontFamily: FONT_BODY, fontSize: 22, fontWeight: weight, color, marginTop: 12}}>{children}</div>
);
