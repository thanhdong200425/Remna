import React from "react";
import {UI} from "../copy";
import {COLORS} from "../theme";
import {AppLabel, MailIcon, MessagesIcon, NotesIcon, RemnaIcon} from "./AppIcons";
import {PHONE} from "./PhoneFrame";

// An Android share sheet with one row of apps. All numbers are in screen coordinates (424 x 942).
export const SHEET = {
  height: 230,
  top: PHONE.screenHeight - 230,
  cellWidth: 98,
  cellLeft: 16,
  iconSize: 66,
  iconTop: 52, // inside the sheet
} as const;

// Center of the Remnas icon on the screen. The tap ripple uses it.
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
        borderRadius: "32px 32px 0 0",
        boxShadow: "0 -12px 40px rgba(20,26,38,0.25)",
        transform: `translateY(${(1 - slide) * (SHEET.height + 80)}px)`,
        zIndex: 20,
      }}
    >
      <div
        style={{
          position: "absolute",
          left: "50%",
          top: 14,
          width: 50,
          height: 5,
          marginLeft: -25,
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
                    inset: -7,
                    borderRadius: SHEET.iconSize * 0.26 + 7,
                    border: `4px solid ${COLORS.cobalt}`,
                    opacity: highlight,
                    boxShadow: `0 0 0 ${5 + pulse * 12}px rgba(43,75,255,${0.25 * (1 - pulse) * highlight})`,
                  }}
                />
              ) : null}
              {icons[i]}
            </div>
            <AppLabel color={isRemna ? COLORS.cobalt : COLORS.muted} weight={isRemna ? 700 : 500}>
              {name}
            </AppLabel>
          </div>
        );
      })}
    </div>
  );
};
