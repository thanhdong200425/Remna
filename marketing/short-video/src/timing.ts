// Scene timing, in frames at 30 fps. Total is 510 frames (17 seconds).
export const SCENES = {
  hook: {from: 0, duration: 75}, // 0.0 - 2.5 s
  pile: {from: 75, duration: 105}, // 2.5 - 6.0 s
  pain: {from: 180, duration: 45}, // 6.0 - 7.5 s
  fix: {from: 225, duration: 185}, // 7.5 - 13.7 s
  end: {from: 410, duration: 100}, // 13.7 - 17.0 s
} as const;

// In the last frames the scene-1 poster comes back behind the end card (for a smooth loop).
export const LOOP_FRAMES = 10;
