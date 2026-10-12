import type { Kind } from "./kinds";

export const DEMO_PHASES = [
  "screenshot",
  "analysis",
  "selection",
  "ready",
] as const;

export type DemoPhase = 0 | 1 | 2 | 3;

// The last step of a demo. The word demo has one more step than the others, because the visitor
// chooses the word before the result is ready.
export function finalDemoPhase(kind: Kind): DemoPhase {
  return kind === "word" ? 3 : 2;
}

export type DemoPlayback = {
  phase: DemoPhase;
  playing: boolean;
  started: boolean;
};

export function createDemoPlayback(autoplay = false): DemoPlayback {
  return {
    phase: 0,
    playing: autoplay,
    started: autoplay,
  };
}

export function startDemoPlayback(
  playback: DemoPlayback,
  autoplay = true,
): DemoPlayback {
  if (playback.started) return playback;

  return {
    ...playback,
    playing: autoplay,
    started: true,
  };
}

export function advanceDemoPlayback(
  playback: DemoPlayback,
  finalPhase: DemoPhase = 2,
): DemoPlayback {
  if (!playback.playing) return playback;

  if (playback.phase >= finalPhase) return playback;

  const nextPhase = (playback.phase + 1) as DemoPhase;

  return {
    ...playback,
    phase: nextPhase,
    playing: nextPhase < finalPhase,
  };
}

export function replayDemoPlayback(autoplay = true): DemoPlayback {
  return {
    phase: 0,
    playing: autoplay,
    started: true,
  };
}

export function selectDemoPhase(phase: DemoPhase): DemoPlayback {
  return {
    phase,
    playing: false,
    started: true,
  };
}

export function toggleDemoPlayback(
  playback: DemoPlayback,
  finalPhase: DemoPhase = 2,
): DemoPlayback {
  if (playback.playing) {
    return { ...playback, playing: false };
  }

  if (playback.phase >= finalPhase) {
    return replayDemoPlayback();
  }

  return {
    ...playback,
    playing: true,
    started: true,
  };
}
