# Remnas short video (Remotion)

One 22.5-second vertical video (1080x1920, 30 fps) for TikTok and Instagram Reels.
Idea: "POV: 1,248 screenshots". First the problem, then the Remnas flow, then four other kinds, then
"Get it on Google Play".

- Composition: `Remnas`. Output file: `out/remnas-google-play.mp4`.
- The video has no audio. Add a sound in the TikTok editor.
- All content is synthetic (no real photos or people). The event, the café and the names are invented.
- The app screens are real captures of the app code (see "App screens" below). They are not drawn by hand.

## Setup

- Use Node 24 and Yarn classic (1.22.22).
- Run `yarn install` in this folder.
- The first render downloads Chrome Headless Shell. This is normal.
- Remotion has its own ffmpeg. You do not need to install ffmpeg.

## Preview and render

```sh
yarn studio        # preview, choose the composition "Remnas"
yarn render        # writes out/remnas-google-play.mp4
yarn cover         # writes out/cover.png (frame 0)
yarn stills        # writes check frames to out/stills/
yarn stills:debug  # same idea, with the unsafe TikTok zones drawn in red
yarn typecheck     # TypeScript check
```

## Where to edit

- Text: `src/copy.ts`. Captions, the four kinds, the share sheet labels and the end card are there.
  - Captions: keep them to 2 lines. After a text change, run `yarn stills` and look at the frames.
- Colors, fonts, safe-zone numbers: `src/theme.ts`. The colors are the brand colors of the app icon
  and the paywall (cobalt, ink, lime).
- Scene timing (frames): `src/timing.ts`. If you change a scene length, also change `durationInFrames`
  in `src/theme.ts` (`VIDEO`).
- Scenes: `src/scenes/` (one file per scene). Shared parts: `src/components/`.
- Phone frame: `src/components/PhoneFrame.tsx`. The screen is 424 x 942, the ratio of the captures
  (412 x 915 dp).

## Scenes

| Scene | Time | File |
| --- | --- | --- |
| Hook: poster, screenshot flash | 0.0 - 2.5 s | `SceneHook.tsx` |
| The pile: 12 to 1,248 screenshots | 2.5 - 6.0 s | `ScenePile.tsx` |
| The pain: "The meetup was last Saturday." | 6.0 - 7.5 s | `ScenePain.tsx` |
| The fix: share sheet, Analyzing, Review event, Saved event | 7.5 - 13.8 s | `SceneFix.tsx` |
| Other kinds: word, place, task, note | 13.8 - 18.5 s | `SceneKinds.tsx` |
| End card: icon, Google Play badge, "Free to start" | 18.5 - 22.5 s | `SceneEnd.tsx` |

## Files in `public/`

- `screens/*.png` — real app screens, 1236 x 2745 (412 x 915 dp at 3x).
- `sample-event.png` — the event poster that the app draws for its onboarding sample.
- `stickers/*.png` — the kind stickers of the app intro.
- `icon.png` — the Play Store icon (Peek on cobalt).
- `wordmark-white.svg` — the "remnas" wordmark.
- `google-play-badge.png` — the official "Get it on Google Play" badge, downloaded from Google.
  Do not change its colors or shape. Keep the clear space around it. The end card shows the
  trademark line that Google asks for.

## App screens

`capture/VideoShotsCapture.kt` is an Android test that draws the real screens with made-up data and
saves them as PNG files. It does not call the backend or the AI. The sample clock is fixed to
13 October 2026, so the poster and the draft both say Saturday, October 24, 2026.

To capture again after the app UI changes:

1. Copy the file to `android/app/src/androidTest/java/com/dong/remna/videoshots/`
   (in a copy of `android/`, so the real project does not change).
2. Build: `./gradlew :app:assembleDebug :app:assembleDebugAndroidTest`.
3. Start an emulator copy that throws away every change at exit:
   `emulator -avd Pixel_10_Pro_XL -read-only -no-window -port 5560`.
4. Set its time zone: `adb -s emulator-5560 shell cmd alarm set-timezone America/New_York`.
5. Install both APK files, then run:
   `adb -s emulator-5560 shell am instrument -w -e class com.dong.remna.videoshots.VideoShotsCapture -e shotWidth 412 -e shotHeight 915 com.dong.remnas.debug.test/androidx.test.runner.AndroidJUnitRunner`
6. Pull the files:
   `adb -s emulator-5560 exec-out run-as com.dong.remnas.debug tar c -C files videoshots | tar x`
7. Copy the PNG files into `public/screens/`, `public/stickers/` and `public/sample-event.png`.
