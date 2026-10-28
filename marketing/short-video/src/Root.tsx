import React from "react";
import {AbsoluteFill, Composition, Sequence} from "remotion";
import {CopyProvider} from "./audience";
import {Background} from "./components/Background";
import type {Audience} from "./copy";
import {SceneEnd} from "./scenes/SceneEnd";
import {SceneFix} from "./scenes/SceneFix";
import {SceneHook} from "./scenes/SceneHook";
import {ScenePain} from "./scenes/ScenePain";
import {ScenePile} from "./scenes/ScenePile";
import {SAFE, VIDEO} from "./theme";
import {SCENES} from "./timing";

type VideoProps = {
  // Which text the video shows. See COPY in copy.ts.
  audience: Audience;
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

// One video for both audiences. The scenes and the timing are the same. Only the text is different.
export const RemnaVideo: React.FC<VideoProps> = ({audience, debug}) => (
  <CopyProvider audience={audience}>
    <AbsoluteFill>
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
      <Sequence from={SCENES.end.from} durationInFrames={SCENES.end.duration}>
        <SceneEnd />
      </Sequence>
      {debug ? <SafeZoneOverlay /> : null}
    </AbsoluteFill>
  </CopyProvider>
);

// One composition per audience. The id is the name you pass to `remotion render`.
const COMPOSITIONS: {id: string; audience: Audience}[] = [
  {id: "RemnaPov", audience: "adults"},
  {id: "RemnaParents", audience: "parents"},
];

export const RemnaRoot: React.FC = () => (
  <>
    {COMPOSITIONS.map(({id, audience}) => (
      <Composition
        key={id}
        id={id}
        component={RemnaVideo}
        durationInFrames={VIDEO.durationInFrames}
        fps={VIDEO.fps}
        width={VIDEO.width}
        height={VIDEO.height}
        defaultProps={{audience, debug: false}}
      />
    ))}
  </>
);
