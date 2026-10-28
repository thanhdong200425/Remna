import React from "react";
import {UI} from "../copy";
import {COLORS} from "../theme";
import {AppLabel, MailIcon, MessagesIcon, NotesIcon, RemnaIcon} from "./AppIcons";
import {PHONE} from "./PhoneFrame";

// An Android share sheet with one row of apps. All numbers are in screen coordinates (552 x 947).
export const SHEET = {
  height: 280,
  top: PHONE.screenHeight - 280,
  cellWidth: 126,
  cellLeft: 24,
  iconSize: 92,
  iconTop: 70, // inside the sheet
} as const;

// Center of the Remna icon on the screen. The tap ripple uses it.
export const REMNA_TAP = {
  x: SHEET.cellLeft + SHEET.cellWidth * 3.5,
  y: SHEET.top + SHEET.iconTop + SHEET.iconSize / 2,
} as const;

export const ShareSheet: React.FC<{
  slide: number; // 0 = hidden, 1 = shown
  highlight: number; // 0 - 1, strength of the Remna ring
  press: number; // 0 - 1, the Remna icon is pressed
  pulse: number; // 0 - 1, ring pulse
}> = ({slide, highlight, press, pulse}) => {
  const icons = [
    <MessagesIcon key="m" size={SHEET.iconSize} />,
    <MailIcon key="a" size={SHEET.iconSize} />,
    <NotesIcon key="n" size={SHEET.iconSize} />,
    <RemnaIcon key="r" size={SHEET.iconSize} />,
  ];
  return (
    <div
      style={{
        position: "absolute",
        left: 0,
        top: SHEET.top,
        width: PHONE.screenWidth,
        height: SHEET.height + 40,
        background: COLORS.card,
        borderRadius: "40px 40px 0 0",
        boxShadow: "0 -12px 40px rgba(20,26,38,0.25)",
        transform: `translateY(${(1 - slide) * (SHEET.height + 80)}px)`,
        zIndex: 20,
      }}
    >
      <div
        style={{
          position: "absolute",
          left: "50%",
          top: 16,
          width: 64,
          height: 6,
          marginLeft: -32,
          borderRadius: 3,
          background: COLORS.outline,
        }}
      />
      {UI.shareApps.map((name, i) => {
        const isRemna = i === 3;
        const scale = isRemna ? 1 - press * 0.1 : 1;
        return (
          <div
            key={name}
            style={{
              position: "absolute",
              left: SHEET.cellLeft + i * SHEET.cellWidth,
              top: SHEET.iconTop,
              width: SHEET.cellWidth,
              display: "flex",
              flexDirection: "column",
              alignItems: "center",
            }}
          >
            <div style={{position: "relative", transform: `scale(${scale})`}}>
              {isRemna ? (
                <div
                  style={{
                    position: "absolute",
                    inset: -9,
                    borderRadius: SHEET.iconSize * 0.26 + 9,
                    border: `5px solid ${COLORS.primary}`,
                    opacity: highlight,
                    boxShadow: `0 0 0 ${6 + pulse * 14}px rgba(59,104,174,${0.22 * (1 - pulse) * highlight})`,
                  }}
                />
              ) : null}
              {icons[i]}
            </div>
            <AppLabel color={isRemna ? COLORS.primaryInk : COLORS.muted} weight={isRemna ? 700 : 500}>
              {name}
            </AppLabel>
          </div>
        );
      })}
    </div>
  );
};
