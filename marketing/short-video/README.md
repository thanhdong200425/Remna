# Remnas short videos (Remotion)

Two 17-second vertical videos (1080x1920, 30 fps) for TikTok and Instagram Reels.
Idea: "POV: 1,248 screenshots". First the problem, then the Remnas flow, then the waitlist.

| Composition | Audience | Event on the poster | Output file |
| --- | --- | --- | --- |
| `RemnaPov` | Young working adults | Northside Design Meetup | `out/remna-pov-screenshots.mp4` |
| `RemnaParents` | Parents of school children | Grade 2 School Play | `out/remna-parents-school-play.mp4` |

- Both videos use the same scenes, timing and look. Only the text is different.
- Why: the market test compares the two audiences. If the videos also had a different style, we could not know which difference changed the result.

The videos have no audio. Add a sound in the TikTok editor.
All content is synthetic (no real photos, people or brand logos). The school and the event are invented.

## Setup

- Use Node 24 and Yarn classic (1.22.22).
- Run `yarn install` in this folder.
- The first render downloads Chrome Headless Shell. This is normal.
- Remotion has its own ffmpeg. You do not need to install ffmpeg.

## Preview

```sh
yarn studio
```

Open the link in the terminal. Choose the composition `RemnaPov` or `RemnaParents`.

## Render

Young working adults (`RemnaPov`):

```sh
yarn render   # writes out/remna-pov-screenshots.mp4
yarn cover    # writes out/cover.png (frame 0)
yarn stills   # writes check frames to out/stills/
yarn stills:debug  # same idea, with the unsafe TikTok zones drawn in red
```

Parents (`RemnaParents`):

```sh
yarn render:parents   # writes out/remna-parents-school-play.mp4
yarn cover:parents    # writes out/cover-parents.png (frame 0)
yarn stills:parents   # writes check frames to out/stills-parents/
yarn stills:debug:parents  # writes out/stills-debug-parents/, with the unsafe zones in red
```

Both:

```sh
yarn typecheck     # TypeScript check
```

## Where to edit

- Text and event data: `src/copy.ts`. All captions, UI strings and the events are there.
  - `COPY.adults` is the text of `RemnaPov`. `COPY.parents` is the text of `RemnaParents`.
  - `UI`, `COUNTER` and `END_CARD` are the same in both videos.
  - Poster title: 3 lines, at most 10 letters each. Longer lines go out of the poster.
  - Captions: keep them to 2 lines. After a text change, run `yarn stills` or `yarn stills:parents` and look at the frames.
- A new audience: add one entry to `COPY` in `src/copy.ts` and one entry to `COMPOSITIONS` in `src/Root.tsx`. Then add its `render` script to `package.json`.
- How a scene gets its text: `useCopy()` from `src/audience.tsx`. `Root.tsx` sets the audience with `<CopyProvider>`.
- Colors, fonts, safe-zone numbers: `src/theme.ts`.
- Scene timing (frames): `src/timing.ts`. If you change a scene length, also change `durationInFrames` in `src/theme.ts` (`VIDEO`).
- Scenes: `src/scenes/` (one file per scene). Shared parts: `src/components/`.

## Scenes

| Scene | Time | File |
| --- | --- | --- |
| Hook: poster, screenshot flash | 0.0 - 2.5 s | `SceneHook.tsx` |
| The pile: 12 to 1,248 screenshots | 2.5 - 6.0 s | `ScenePile.tsx` |
| The pain: "The meetup / The school play was last Friday." | 6.0 - 7.5 s | `ScenePain.tsx` |
| The fix: share sheet, scan, save | 7.5 - 13.7 s | `SceneFix.tsx` |
| End card: waitlist | 13.7 - 17.0 s | `SceneEnd.tsx` |

## Safe zones

TikTok and Reels buttons cover the top 220 px, the bottom 420 px and the right 160 px.
Captions and important UI stay out of these areas.

## Look

- Remnas UI inside the phone uses the Android "Harbor Blue" colors.
- Poster and fonts (Manrope, DM Sans, DM Mono) come from the landing page.

## License note

Remotion is free for individuals and for companies with up to 3 people.
Larger companies need a paid Remotion license. See https://www.remotion.dev/license
