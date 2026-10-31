import React from "react";
import {Img, staticFile} from "remotion";
import {FONT_BODY} from "../theme";

// The Remnas app icon: Peek on cobalt, the Play Store icon (512 x 512), in a rounded square.
export const RemnaIcon: React.FC<{size: number; ring?: number}> = ({size, ring = 0}) => (
  <Img
    src={staticFile("icon.png")}
    style={{
      width: size,
      height: size,
      borderRadius: size * 0.26,
      flex: "0 0 auto",
      display: "block",
      boxShadow: `0 0 0 ${ring}px #FFFFFF, 0 6px 18px rgba(20, 26, 38, 0.18)`,
    }}
  />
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
  <div
    style={{
      fontFamily: FONT_BODY,
      fontSize: 16,
      lineHeight: 1.2,
      fontWeight: weight,
      color,
      marginTop: 9,
      textAlign: "center",
      width: 90,
    }}
  >
    {children}
  </div>
);
