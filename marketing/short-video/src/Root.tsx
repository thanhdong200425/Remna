import React from "react";
import {AbsoluteFill, Audio, Composition, Sequence, interpolate, staticFile} from "remotion";
import {Background} from "./components/Background";
import {SceneEnd} from "./scenes/SceneEnd";
import {SceneFix} from "./scenes/SceneFix";
import {SceneHook} from "./scenes/SceneHook";
import {SceneKinds} from "./scenes/SceneKinds";
import {ScenePain} from "./scenes/ScenePain";
import {ScenePile} from "./scenes/ScenePile";
import {SAFE, VIDEO} from "./theme";
import {MUSIC, SCENES} from "./timing";

type VideoProps = {
  // Draws the unsafe zones in red. Use it only to check a still frame.
  debug: boolean;
};

const SafeZoneOverlay: React.FC = () => (
  <AbsoluteFill style={{pointerEvents: "none", zIndex: 1000}}>
    <div style={{position: "absolute", left: 0, top: 0, width: VIDEO.width, height: SAFE.top, background: "rgba(255,0,0,0.22)"}} />
    <div
      style={{
        position: "absolute",
        left: 0,
        top: VIDEO.height - SAFE.bottom,
        width: VIDEO.width,
        height: SAFE.bottom,
        background: "rgba(255,0,0,0.22)",
      }}
    />
    <div
      style={{
        position: "absolute",
        left: VIDEO.width - SAFE.right,
        top: SAFE.top,
        width: SAFE.right,
        height: VIDEO.height - SAFE.top - SAFE.bottom,
        background: "rgba(255,0,0,0.22)",
      }}
    />
    <div style={{position: "absolute", left: VIDEO.width / 2 - 1, top: 0, width: 2, height: VIDEO.height, background: "rgba(0,160,0,0.5)"}} />
  </AbsoluteFill>
);

// Fades in at the start and out at the end, so the loop back to frame 0 is quiet.
const musicVolume = (frame: number): number =>
  interpolate(
    frame,
    [0, MUSIC.fadeInFrames, VIDEO.durationInFrames - MUSIC.fadeOutFrames, VIDEO.durationInFrames - 1],
    [0, 1, 1, 0],
    {extrapolateLeft: "clamp", extrapolateRight: "clamp"},
  );

export const RemnaVideo: React.FC<VideoProps> = ({debug}) => (
  <AbsoluteFill>
    <Audio src={staticFile(MUSIC.file)} trimBefore={MUSIC.startSeconds * VIDEO.fps} volume={musicVolume} />
    <Background />
    <Sequence from={SCENES.hook.from} durationInFrames={SCENES.hook.duration}>
      <SceneHook />
    </Sequence>
    <Sequence from={SCENES.pile.from} durationInFrames={SCENES.pile.duration}>
      <ScenePile />
    </Sequence>
    <Sequence from={SCENES.pain.from} durationInFrames={SCENES.pain.duration}>
      <ScenePain />
    </Sequence>
    <Sequence from={SCENES.fix.from} durationInFrames={SCENES.fix.duration}>
      <SceneFix />
    </Sequence>
    <Sequence from={SCENES.kinds.from} durationInFrames={SCENES.kinds.duration}>
      <SceneKinds />
    </Sequence>
    <Sequence from={SCENES.end.from} durationInFrames={SCENES.end.duration}>
      <SceneEnd />
    </Sequence>
    {debug ? <SafeZoneOverlay /> : null}
  </AbsoluteFill>
);

// The id is the name you pass to `remotion render`.
export const RemnaRoot: React.FC = () => (
  <Composition
    id="Remnas"
    component={RemnaVideo}
    durationInFrames={VIDEO.durationInFrames}
    fps={VIDEO.fps}
    width={VIDEO.width}
    height={VIDEO.height}
    defaultProps={{debug: false}}
  />
);
