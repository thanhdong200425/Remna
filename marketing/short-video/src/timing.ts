// Scene timing, in frames at 30 fps. Total is 675 frames (22.5 seconds).
export const SCENES = {
  hook: {from: 0, duration: 75}, // 0.0 - 2.5 s
  pile: {from: 75, duration: 105}, // 2.5 - 6.0 s
  pain: {from: 180, duration: 45}, // 6.0 - 7.5 s
  fix: {from: 225, duration: 190}, // 7.5 - 13.8 s
  kinds: {from: 415, duration: 140}, // 13.8 - 18.5 s
  end: {from: 555, duration: 120}, // 18.5 - 22.5 s
} as const;

// In the last frames the scene-1 poster comes back behind the end card (for a smooth loop).
export const LOOP_FRAMES = 10;

// The music: "All In" by Everet Almond, from the YouTube Audio Library (no attribution required).
// The file is in public/music and is not in git. The video plays the part from 0:09 to 0:31.5.
export const MUSIC = {
  file: "music/all-in-everet-almond.mp3",
  startSeconds: 9,
  fadeInFrames: 6, // a short fade, so the cut into the song does not click
  fadeOutFrames: 45, // 1.5 s, during the end card
} as const;
