import React from "react";
import {Easing, interpolate} from "remotion";
import {UI} from "../copy";
import {COLORS, FONT_BODY} from "../theme";
import {PHONE} from "./PhoneFrame";
import {Poster, POSTER} from "./Poster";
import {ScreenshotTile} from "./ScreenshotTile";

// A camera-roll grid. New tiles drop in at the top-left and push the older tiles away.
export const GRID = {
  columns: 4,
  gap: 3,
  headerHeight: 104,
  tileWidth: (PHONE.screenWidth - 3 * 3) / 4,
  tileHeight: ((PHONE.screenWidth - 3 * 3) / 4) * (POSTER.height / POSTER.width),
  viewHeight: PHONE.screenHeight - 104,
  oldTiles: 11, // the poster is the 12th picture, so the counter starts at 12
} as const;

const ROW = GRID.tileHeight + GRID.gap;
const COL = GRID.tileWidth + GRID.gap;

// Time (in scene frames) when new tile number k (1, 2, 3, ...) is added.
// First 64 tiles come fast and faster. Then 8 more tiles come slowly.
const FAST = 64;
const SLOW = 8;
export const INSERT_TIMES: number[] = [
  ...Array.from({length: FAST}, (_, i) => Math.round(2 + 60 * (1 - Math.pow(1 - (i + 1) / FAST, 1.5)))),
  ...Array.from({length: SLOW}, (_, i) => 66 + 5 * (i + 1)),
];
export const TOTAL_NEW = INSERT_TIMES.length;
export const GRID_DONE_TIME = INSERT_TIMES[TOTAL_NEW - 1] + 8;

const SHIFT_FRAMES = 7;
const shiftProgress = (delta: number): number =>
  delta <= 0 ? 0 : Easing.out(Easing.cubic)(Math.min(1, delta / SHIFT_FRAMES));

// Position of item j in the grid, as a fractional slot number.
// j <= 0 are old pictures (the poster is j = 0). j >= 1 are the new tiles.
const slotOf = (j: number, t: number): number => {
  let slot = j <= 0 ? -j : 0;
  for (let k = Math.max(j, 0) + 1; k <= TOTAL_NEW; k++) {
    slot += shiftProgress(t - INSERT_TIMES[k - 1]);
  }
  return slot;
};

const slotXY = (slot: number): {x: number; y: number} => ({
  x: (slot % GRID.columns) * COL,
  y: Math.floor(slot / GRID.columns) * ROW,
});

// A tile moves along its row. When it jumps to the next row, we fade it out at the old place and
// fade it in at the new place (two copies). This avoids a long diagonal slide across the grid.
type Spot = {x: number; y: number; opacity: number};
const spots = (slot: number): Spot[] => {
  const lo = Math.floor(slot);
  const frac = slot - lo;
  const a = slotXY(lo);
  const b = slotXY(lo + 1);
  if (frac < 0.001) {
    return [{...a, opacity: 1}];
  }
  if ((lo + 1) % GRID.columns === 0) {
    return [
      {...a, opacity: 1 - frac},
      {...b, opacity: frac},
    ];
  }
  return [{x: a.x + (b.x - a.x) * frac, y: a.y, opacity: 1}];
};

// Where the poster tile is at the end (used to scroll back to it in scene 3).
export const posterEndPosition = (): {x: number; y: number} => slotXY(slotOf(0, GRID_DONE_TIME + 10));

export const PosterTile: React.FC = () => (
  <div style={{width: GRID.tileWidth, height: GRID.tileHeight, overflow: "hidden", borderRadius: 6}}>
    <div style={{transform: `scale(${GRID.tileWidth / POSTER.width})`, transformOrigin: "0 0", width: POSTER.width}}>
      <Poster />
    </div>
  </div>
);

export const Gallery: React.FC<{
  t: number; // scene time that drives the tiles
  scrollY?: number;
  dim?: number; // 0 - 1, how much the other tiles fade
  hidePoster?: boolean;
  posterGrey?: number; // 0 - 1
  blur?: number;
}> = ({t, scrollY = 0, dim = 0, hidePoster = false, posterGrey = 0, blur = 0}) => {
  const items: React.ReactNode[] = [];
  const firstJ = -GRID.oldTiles;
  for (let j = firstJ; j <= TOTAL_NEW; j++) {
    let appear = 1;
    if (j >= 1) {
      const born = INSERT_TIMES[j - 1];
      if (t < born) {
        continue;
      }
      appear = interpolate(t - born, [0, 6], [0, 1], {
        extrapolateRight: "clamp",
        easing: Easing.out(Easing.back(1.8)),
      });
    }
    const isPoster = j === 0;
    if (isPoster && hidePoster) {
      continue;
    }
    const dropY = (1 - appear) * -50;
    spots(slotOf(j, t)).forEach((spot, copy) => {
      const screenY = spot.y - scrollY;
      if (screenY > GRID.viewHeight + 40 || screenY < -GRID.tileHeight - 40) {
        return;
      }
      items.push(
        <div
          key={`${j}-${copy}`}
          style={{
            position: "absolute",
            left: spot.x,
            top: screenY,
            width: GRID.tileWidth,
            height: GRID.tileHeight,
            opacity: Math.min(1, appear * 1.5) * spot.opacity * (isPoster ? 1 : 1 - dim),
            transform: `translateY(${dropY}px) scale(${0.7 + 0.3 * appear})`,
            filter: isPoster && posterGrey > 0 ? `grayscale(${posterGrey}) brightness(1.03)` : undefined,
          }}
        >
          {isPoster ? <PosterTile /> : <ScreenshotTile seed={`tile-${j}`} width={GRID.tileWidth} height={GRID.tileHeight} />}
        </div>,
      );
    });
  }
  return (
    <div style={{position: "absolute", inset: 0, background: COLORS.background, isolation: "isolate"}}>
      <div
        style={{
          position: "absolute",
          left: 0,
          top: GRID.headerHeight,
          width: PHONE.screenWidth,
          height: GRID.viewHeight,
          overflow: "hidden",
          filter: blur > 0 ? `blur(${blur}px)` : undefined,
        }}
      >
        {items}
      </div>
      <div
        style={{
          position: "absolute",
          left: 0,
          right: 0,
          top: 0,
          height: GRID.headerHeight,
          background: COLORS.background,
          zIndex: 10,
          display: "flex",
          alignItems: "flex-end",
          padding: "0 26px 16px",
          fontFamily: FONT_BODY,
          fontWeight: 700,
          fontSize: 36,
          color: COLORS.heading,
          letterSpacing: "-0.02em",
        }}
      >
        {UI.galleryTitle}
      </div>
    </div>
  );
};

// The scene time used when the pile is finished (scenes 3 and 4 show this fixed state).
export const PILE_FINAL_TIME = GRID_DONE_TIME + 10;

// Scroll position that puts the poster tile in the middle of the grid area.
export const posterFocusScroll = (): number =>
  posterEndPosition().y + GRID.tileHeight / 2 - GRID.viewHeight / 2;

// Where the grey poster card sits when it is lifted out of the grid (screen coordinates).
export const LIFT = {
  fromCenter: {x: GRID.tileWidth / 2, y: GRID.headerHeight + GRID.viewHeight / 2},
  fromScale: GRID.tileWidth / POSTER.width,
  toCenter: {x: PHONE.screenWidth / 2, y: PHONE.screenHeight / 2},
  toScale: 0.4674,
} as const;
