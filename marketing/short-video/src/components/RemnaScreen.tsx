import React from "react";
import {Easing, interpolate, interpolateColors, spring, useVideoConfig} from "remotion";
import {useCopy} from "../audience";
import {UI} from "../copy";
import {COLORS, FONT_BODY} from "../theme";
import {Icon, type IconName} from "./Icon";
import {PHONE} from "./PhoneFrame";
import {Poster, POSTER} from "./Poster";

// The Remna screen in the app flow: scan the poster, then show the result card.
// All numbers are in screen coordinates (552 x 947).
const CARD = {left: 20, width: PHONE.screenWidth - 40, top: 420, height: 448, padding: 28} as const;
const BUTTON = {top: 344, height: 76} as const;

// Center of the "Add to Calendar" button. The tap ripple uses it.
export const BUTTON_TAP = {
  x: PHONE.screenWidth / 2,
  y: CARD.top + BUTTON.top + BUTTON.height / 2,
} as const;

const clamp = {extrapolateLeft: "clamp", extrapolateRight: "clamp"} as const;

const DetectBox: React.FC<{x: number; y: number; w: number; h: number; show: number}> = ({x, y, w, h, show}) => (
  <div
    style={{
      position: "absolute",
      left: x,
      top: y,
      width: w,
      height: h,
      borderRadius: 14,
      border: `5px solid ${COLORS.primary}`,
      background: "rgba(59,104,174,0.14)",
      opacity: show,
      transform: `scale(${0.94 + 0.06 * show})`,
    }}
  />
);

const Row: React.FC<{icon: IconName; text: string; big?: boolean; show: number}> = ({icon, text, big, show}) => (
  <div
    style={{
      display: "flex",
      alignItems: "center",
      gap: 16,
      height: 70,
      padding: "0 14px",
      borderRadius: 20,
      background: COLORS.fieldFill,
      border: `2px solid ${COLORS.divider}`,
      opacity: show,
      transform: `translateY(${(1 - show) * 26}px)`,
    }}
  >
    <div
      style={{
        width: 46,
        height: 46,
        borderRadius: "50%",
        background: COLORS.primarySoft,
        display: "flex",
        alignItems: "center",
        justifyContent: "center",
        flex: "0 0 auto",
      }}
    >
      <Icon name={icon} size={28} color={COLORS.primaryInk} strokeWidth={1.2} />
    </div>
    <div
      style={{
        fontFamily: FONT_BODY,
        fontSize: big ? 28 : 24,
        fontWeight: big ? 700 : 500,
        color: big ? COLORS.heading : COLORS.body,
        letterSpacing: big ? "-0.01em" : 0,
        whiteSpace: "nowrap",
      }}
    >
      {text}
    </div>
  </div>
);

export const RemnaScreen: React.FC<{
  f: number; // frames since the app opened
  readyAt: number; // frame when the result card appears
  addedAt: number; // frame when the button changes to "Added"
}> = ({f, readyAt, addedAt}) => {
  const {fps} = useVideoConfig();
  const {event} = useCopy();
  const q = spring({frame: f - readyAt, fps, config: {damping: 17, stiffness: 150}, durationInFrames: 22});
  const scale = interpolate(q, [0, 1], [300 / POSTER.width, 170 / POSTER.width]);
  const previewW = POSTER.width * scale;
  const previewH = POSTER.height * scale;
  const previewTop = interpolate(q, [0, 1], [150, 96]);

  // Scan beam moves down, up, down. It stops when the result is ready.
  const period = 26;
  const phase = (f % period) / period;
  const tri = phase < 0.5 ? phase * 2 : 2 - phase * 2;
  const beamY = tri * (POSTER.height - 120);
  const scanning = interpolate(q, [0, 0.4], [1, 0], clamp);
  const box = (start: number) =>
    interpolate(f, [start, start + 6], [0, 1], {...clamp, easing: Easing.out(Easing.cubic)}) *
    interpolate(q, [0, 0.5], [1, 0], clamp);

  const labelOpacity = interpolate(q, [0, 0.35], [1, 0], clamp);
  const dots = [0, 1, 2].map((i) => 0.35 + 0.65 * Math.max(0, Math.sin((f - i * 3) * 0.45)));

  const cardTop = interpolate(q, [0, 1], [PHONE.screenHeight + 20, CARD.top]);
  const rowShow = (i: number) =>
    interpolate(f, [readyAt + 8 + i * 4, readyAt + 8 + i * 4 + 8], [0, 1], {
      ...clamp,
      easing: Easing.out(Easing.cubic),
    });

  const pressed = interpolate(f, [addedAt - 8, addedAt - 5, addedAt - 1, addedAt + 4], [0, 1, 1, 0], clamp);
  // The old label fades out first, then the new label fades in (so the two never overlap).
  const oldLabel = interpolate(f, [addedAt - 1, addedAt + 1], [1, 0], clamp);
  const added = interpolate(f, [addedAt + 1, addedAt + 4], [0, 1], clamp);
  const bgProgress = interpolate(f, [addedAt - 1, addedAt + 3], [0, 1], clamp);
  const checkPop = spring({frame: f - addedAt, fps, config: {damping: 9, stiffness: 220}, durationInFrames: 16});

  return (
    <div style={{position: "absolute", inset: 0, background: COLORS.background}}>
      {/* Poster preview */}
      <div
        style={{
          position: "absolute",
          left: (PHONE.screenWidth - previewW) / 2,
          top: previewTop,
          width: previewW,
          height: previewH,
          borderRadius: 20,
          overflow: "hidden",
          boxShadow: "0 20px 40px rgba(20,26,38,0.22)",
          border: "3px solid #FFFFFF",
          boxSizing: "content-box",
        }}
      >
        <div style={{transform: `scale(${scale})`, transformOrigin: "0 0", width: POSTER.width, height: POSTER.height, position: "relative"}}>
          <Poster />
          <DetectBox x={52} y={296} w={450} h={262} show={box(12)} />
          <DetectBox x={52} y={594} w={452} h={46} show={box(22)} />
          <DetectBox x={52} y={646} w={452} h={46} show={box(30)} />
          <div
            style={{
              position: "absolute",
              left: 0,
              right: 0,
              top: beamY,
              height: 120,
              opacity: scanning,
              background: "linear-gradient(180deg, rgba(59,104,174,0) 0%, rgba(59,104,174,0.32) 85%, rgba(59,104,174,0.5) 100%)",
              borderBottom: `5px solid ${COLORS.primary}`,
            }}
          />
        </div>
      </div>

      {/* "Extracting" label */}
      <div
        style={{
          position: "absolute",
          left: 0,
          right: 0,
          top: 716,
          display: "flex",
          justifyContent: "center",
          opacity: labelOpacity,
        }}
      >
        <div
          style={{
            display: "flex",
            alignItems: "center",
            gap: 16,
            padding: "16px 28px",
            borderRadius: 40,
            background: COLORS.primarySoft,
            color: COLORS.onPrimarySoft,
            fontFamily: FONT_BODY,
            fontWeight: 700,
            fontSize: 28,
          }}
        >
          <span style={{display: "flex", gap: 6}}>
            {dots.map((o, i) => (
              <span
                key={i}
                style={{width: 11, height: 11, borderRadius: "50%", background: COLORS.primary, opacity: o}}
              />
            ))}
          </span>
          {UI.extracting}
        </div>
      </div>

      {/* Result card */}
      <div
        style={{
          position: "absolute",
          left: CARD.left,
          top: cardTop,
          width: CARD.width,
          height: CARD.height,
          padding: CARD.padding,
          boxSizing: "border-box",
          borderRadius: 36,
          background: COLORS.card,
          boxShadow: "0 -10px 40px rgba(20,26,38,0.14)",
        }}
      >
        <div
          style={{
            display: "inline-flex",
            alignItems: "center",
            gap: 10,
            height: 44,
            padding: "0 18px 0 14px",
            borderRadius: 22,
            background: COLORS.successSoft,
            color: COLORS.success,
            fontFamily: FONT_BODY,
            fontWeight: 700,
            fontSize: 24,
          }}
        >
          <Icon name="check" size={24} color={COLORS.success} strokeWidth={1.4} />
          {UI.ready}
        </div>
        <div style={{display: "flex", flexDirection: "column", gap: 10, marginTop: 20}}>
          <Row icon="calendar" text={event.titleLines.join(" ")} big show={rowShow(0)} />
          <Row icon="clock" text={event.date} show={rowShow(1)} />
          <Row icon="pin" text={event.place} show={rowShow(2)} />
        </div>
        <div
          style={{
            position: "absolute",
            left: CARD.padding,
            right: CARD.padding,
            top: BUTTON.top,
            height: BUTTON.height,
            transform: `scale(${1 - pressed * 0.04})`,
            opacity: rowShow(2),
          }}
        >
          <div
            style={{
              position: "absolute",
              inset: 0,
              borderRadius: BUTTON.height / 2,
              background: interpolateColors(bgProgress, [0, 1], [COLORS.primary, COLORS.success]),
              boxShadow: "0 10px 24px rgba(59,104,174,0.3)",
              color: "#FFFFFF",
              fontFamily: FONT_BODY,
              fontWeight: 600,
            }}
          >
            <div
              style={{
                position: "absolute",
                inset: 0,
                display: "flex",
                alignItems: "center",
                justifyContent: "center",
                fontSize: 28,
                letterSpacing: "0.01em",
                opacity: oldLabel,
              }}
            >
              {UI.addToCalendar}
            </div>
            <div
              style={{
                position: "absolute",
                inset: 0,
                display: "flex",
                alignItems: "center",
                justifyContent: "center",
                gap: 12,
                fontSize: 27,
                opacity: added,
              }}
            >
              <span style={{transform: `scale(${checkPop})`, display: "flex"}}>
                <Icon name="check" size={34} color="#FFFFFF" strokeWidth={1.6} />
              </span>
              {UI.added}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
