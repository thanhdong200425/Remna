import React from "react";
import {useCopy} from "../audience";
import {COLORS, FONT_BODY, FONT_HEAD, FONT_MONO} from "../theme";
import {Icon} from "./Icon";

// The event poster, drawn as a phone screenshot. Style copied from the landing hero (.calendar-card).
// Design size is fixed. To show it smaller, wrap it in a `transform: scale(...)`.
export const POSTER = {width: 552, height: 947} as const;

export const Poster: React.FC = () => {
  const {event} = useCopy();
  return (
    <div
      style={{
        width: POSTER.width,
        height: POSTER.height,
        background: COLORS.posterBg,
        position: "relative",
        overflow: "hidden",
        color: COLORS.posterInk,
        fontFamily: FONT_BODY,
      }}
    >
      {/* Soft shapes */}
      <div
        style={{
          position: "absolute",
          right: -150,
          top: -110,
          width: 460,
          height: 460,
          borderRadius: "50%",
          background: COLORS.posterBlob,
        }}
      />
      <div
        style={{
          position: "absolute",
          right: -60,
          top: 20,
          width: 300,
          height: 300,
          borderRadius: "50%",
          border: `3px solid ${COLORS.amber}`,
          opacity: 0.45,
        }}
      />
      <div
        style={{
          position: "absolute",
          right: 30,
          bottom: 64,
          fontFamily: FONT_HEAD,
          fontWeight: 800,
          fontSize: 290,
          letterSpacing: "-0.06em",
          lineHeight: 1,
          color: COLORS.posterKicker,
          opacity: 0.07,
        }}
      >
        {event.day}
      </div>
      {/* Inner frame */}
      <div
        style={{
          position: "absolute",
          left: 30,
          right: 30,
          top: 66,
          bottom: 30,
          borderRadius: 24,
          border: "2px solid rgba(99, 59, 21, 0.22)",
        }}
      />
      <div style={{position: "absolute", left: 66, right: 44, top: 236}}>
        <div
          style={{
            fontFamily: FONT_MONO,
            fontWeight: 500,
            fontSize: 23,
            letterSpacing: "0.16em",
            color: COLORS.posterKicker,
            marginBottom: 30,
          }}
        >
          {event.kicker}
        </div>
        <div
          style={{
            fontFamily: FONT_HEAD,
            fontWeight: 700,
            fontSize: 80,
            lineHeight: 1,
            letterSpacing: "-0.045em",
            marginBottom: 54,
          }}
        >
          {event.titleLines.map((line) => (
            <div key={line}>{line}</div>
          ))}
        </div>
        <div style={{display: "flex", alignItems: "center", gap: 12, fontSize: 24, fontWeight: 600, marginBottom: 18}}>
          <Icon name="clock" size={30} color={COLORS.posterKicker} strokeWidth={1.2} />
          {event.date}
        </div>
        <div style={{display: "flex", alignItems: "center", gap: 12, fontSize: 24, fontWeight: 600}}>
          <Icon name="pin" size={30} color={COLORS.posterKicker} strokeWidth={1.2} />
          {event.place}
        </div>
      </div>
      <div
        style={{
          position: "absolute",
          left: 66,
          bottom: 74,
          fontFamily: FONT_MONO,
          fontSize: 20,
          opacity: 0.62,
          letterSpacing: "0.02em",
        }}
      >
        {event.details}
      </div>
    </div>
  );
};
