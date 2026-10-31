import React from "react";
import {AbsoluteFill, Easing, Img, interpolate, spring, staticFile, useCurrentFrame, useVideoConfig} from "remotion";
import {CAPTIONS, KINDS} from "../copy";
import {AppScreen, slideIn} from "../components/AppScreen";
import {CAPTION_ZONE} from "../components/Caption";
import {PhoneFrame, PHONE} from "../components/PhoneFrame";
import {COLORS, FONT_HEAD, SAFE} from "../theme";

// The first kind comes in at FIRST. Each kind stays EACH frames.
const FIRST = 8;
const EACH = 32;
const STICKER_WIDTH = 170;

const clamp = {extrapolateLeft: "clamp", extrapolateRight: "clamp"} as const;

// Scene 5: the saved event, then the real draft screens of four other kinds, one after another.
// The caption names the four kinds, and the kind on the phone is lime. Its sticker pops next to the phone.
export const SceneKinds: React.FC = () => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();

  const active = Math.max(-1, Math.min(KINDS.length - 1, Math.floor((frame - FIRST) / EACH)));
  const lead = spring({frame, fps, config: {damping: 16, stiffness: 190}, durationInFrames: 14});

  return (
    <AbsoluteFill>
      <div
        style={{
          position: "absolute",
          left: SAFE.contentLeft - 20,
          width: SAFE.contentRight - SAFE.contentLeft + 20,
          top: CAPTION_ZONE.top,
          height: CAPTION_ZONE.height,
          display: "flex",
          flexDirection: "column",
          alignItems: "center",
          justifyContent: "center",
          textAlign: "center",
          fontFamily: FONT_HEAD,
          fontWeight: 800,
          letterSpacing: "-0.035em",
          color: COLORS.white,
          opacity: Math.min(1, lead * 1.6),
          transform: `translateY(${(1 - lead) * 34}px)`,
        }}
      >
        <div style={{fontSize: 56, lineHeight: 1.1, opacity: 0.85}}>{CAPTIONS.kindsLead}</div>
        <div style={{fontSize: 72, lineHeight: 1.1, marginTop: 10, textWrap: "balance"}}>
          {KINDS.map((kind, i) => (
            <React.Fragment key={kind.label}>
              <span style={{color: i === active ? COLORS.lime : COLORS.white}}>
                {i === 0 ? kind.label : kind.label.toLowerCase()}
              </span>
              {i < KINDS.length - 2 ? ", " : i === KINDS.length - 2 ? " and " : "."}
            </React.Fragment>
          ))}
        </div>
      </div>
      <PhoneFrame statusTone="dark">
        <AppScreen name="saved-event" />
        {KINDS.map((kind, i) => {
          const start = FIRST + i * EACH;
          if (frame < start) {
            return null;
          }
          const p = interpolate(frame, [start, start + 10], [0, 1], {...clamp, easing: Easing.out(Easing.cubic)});
          return (
            <div key={kind.screen} style={slideIn(p)}>
              <AppScreen name={kind.screen} />
            </div>
          );
        })}
      </PhoneFrame>
      {KINDS.map((kind, i) => {
        const start = FIRST + i * EACH + 4;
        const end = FIRST + (i + 1) * EACH + 2;
        if (frame < start || (i < KINDS.length - 1 && frame > end + 8)) {
          return null;
        }
        const pop = spring({frame: frame - start, fps, config: {damping: 11, stiffness: 200}, durationInFrames: 16});
        const out = i < KINDS.length - 1 ? interpolate(frame, [end, end + 8], [1, 0], clamp) : 1;
        const left = i % 2 === 0;
        return (
          <Img
            key={kind.sticker}
            src={staticFile(`stickers/${kind.sticker}.png`)}
            style={{
              position: "absolute",
              width: STICKER_WIDTH,
              left: left ? PHONE.left - 96 : PHONE.left + PHONE.width - STICKER_WIDTH + 96,
              top: PHONE.top + (left ? 150 : 470),
              opacity: out,
              transform: `scale(${pop * (0.6 + 0.4 * out)}) rotate(${left ? -10 : 9}deg)`,
              filter: "drop-shadow(0 18px 30px rgba(5,10,40,0.35))",
              zIndex: 10,
            }}
          />
        );
      })}
    </AbsoluteFill>
  );
};
