# Marketing videos (Remotion shorts, series, What-if episodes)

- Decided: 2026-11-17 to 2026-11-23. Stopped on 2026-11-24 (see `three-week-test.md`).
- Code: `marketing/short-video` (Remotion). Video plan in the main checkout (untracked): `marketing/video-series-plan.md`.
- Output files are on the user's Desktop in `~/Desktop/Remnas Video/`, with one numbered folder per video (`00-shared`, `01-later-ad`, `02-whatif-ep1`, `03-screenshot-files-ep1`, `04-whatif-ep2`, `_archive`). The user chose this layout on 2026-11-23 before uploading the folder to Google Drive.
- Three items were left at the root of that folder on purpose, because Cursor work in `tiktok-vi-01/` (worktree `tiktok-vi`) points to them: `character-e.svg`, `sam-1.svg`, and `looks/places/`.

## Goal

- Short videos (YouTube Shorts, TikTok, 9:16) are marketing for the Remnas app.
- 2026-11-18: the goal is organic promotion of Remnas on TikTok and YouTube Shorts. (The user first wrote "Lexio" by mistake.)
- Remnas appears as a tool inside the story: 1 to 2 real app clips of 3 to 5 seconds per part, chosen by the user.

## Video 1: "LATER stamp" (animated short, 2026-11-17)

- Interview on 2026-11-17. Story (the user's idea): you save many screenshots, forget them, the pile grows, you see a video about Remnas, and it solves the problem.
- Style reference: YouTube channel Iflord, "What If You Were Immortal?" (M_t2ZUz7_pc).
  - Inspired by, must not copy (copyright and "slop").
  - Avoid: black circle head with white eyes, peach crescent, mustard hoodie with drawstrings, night city rain as the hero look.
- User answers:
  - Voice: AI text-to-speech, ElevenLabs. Second person "You...".
  - Length 30 to 45 s. Tone: funny, relatable, bright (not mock-epic, not dark).
  - Viewer: general screenshot hoarders. The main payoff is a calendar event.
  - Discovery scene: a drawn generic short-video app, no YouTube logo.
  - Solution: rescue 1 old screenshot into an event, plus a new habit (share right after the screenshot).
  - Why one screenshot: the app picks one screenshot at a time (single `PickVisualMedia`) and has no batch cleanup. Never show batch or gallery cleanup.
  - App screens: real captures (`marketing/short-video/public/screens`).
  - Character: gender-neutral young adult.
  - Music and SFX mixed into the file. Word-by-word captions synced to the voice.
- Chosen on 2026-11-17:
  - Script B "The LATER stamp" (about 95 words, about 42 s). Options page: `~/Desktop/Remnas Video/script-options.html`, generator `source/script-build.py`.
  - Character E "Mochi": ink `#0B1340` mochi-shaped head, no neck, tiny white dot eyes, white line mouth, lime puffer vest, white long sleeves, cobalt trousers, photo-icon patch. Rig: `character-e.svg` + `source/character-gen-v2a.mjs`.
  - Round 1 (A/B/C, skin + hair) was rejected: "looks like Roblox". The user wants a neutral silhouette head.
  - A second reference the user likes: Giáo Sư Bút "Kẹt dưới hầm 3 tháng với crush" (pwi4PrlOdAA), the same black-head genre.
  - Voice: River (`SAz9YHcvj6GT2YYXdXww`, premade, gender-neutral, calm). An earlier "Jessica" answer was a mis-click. Samples: `~/Desktop/Remnas Video/voice-samples`.
  - Premade voices expire on 2026-12-31 (research), so make the final Starter voice-over before then.
  - ElevenLabs free key first, only to listen (FREE-preview mp3 files, script `source/voice-samples.mjs`, the key is in a gitignored env file in `marketing/short-video/`). The real voice-over needs Starter, because free output can never be used commercially.
  - Music: the user downloads a playful track (marimba / pizzicato) from the YouTube Audio Library into `public/music/`.
- Build (2026-11-17): worktree `~/MyApps/Remna-worktrees/animated-short`, branch `feature/animated-short` (from `origin/main`, no upstream). Composition `RemnasLater` in `marketing/short-video/src/later`.
  - Timing comes from the voice (`timeline.ts`). The free-tier voice shows a "FREE VOICE PREVIEW" watermark.
  - Audio: River voice-over, 18 procedural SFX, word captions, timeline about 45.5 s. Mochi rig, props, sets, camera, phone. Scenes split in `scenes/act1-3.tsx`.
  - Check stills: `node scripts/stills-later.mjs --beats ... --at ...`.
  - Lead decision: the feed clip may show only real app captures (an invented "Added to calendar" card was removed).
  - All 3 acts built, full render 46.1 s (`yarn render:later`). Copy at `~/Desktop/Remnas Video/remnas-later-FREE-VOICE-PREVIEW.mp4`.
  - Open at that time: music, paid voice-over, about 1 s over the 45 s target.
- Feedback on the LATER video (2026-11-17): it feels like an ad and "does not touch real users". Backgrounds are flat and unconvincing. River ignores audio tags (silence at `[laughs]`). The shutter SFX is weak. The stamp SFX is OK.
  - Decision: keep the LATER video as an ad / Play preview, and make a new viral story video (video 2).
  - The LATER video still has the free River voice (regenerate with `yarn tts:later` when needed).

## Video 2: "What if" episode 1 (2026-11-17 to 2026-11-18)

- Concept A: "What if you actually did everything you screenshotted?" (DAY 1 to 30 counter, "you" narration), 60 to 90 s. Remnas only as a soft end (last 3 to 5 s).
- Background style like the YouTube channel "Miko" (What If Goku Trained You, bXSYcV6zW_g): perspective depth, time-of-day light, texture / grain / vignette, many outdoor places. Keep Mochi and add scene lighting.
- Voice: new samples (River, Jessica, Laura, Liam; v3 Creative with tags) once the script exists. Two script versions were requested.
- Chosen on 2026-11-17 evening:
  - Script V2 "The one you keep skipping": a Sam meme from 2023, Day 31 soft end.
  - Voice Laura (v3, stability 0.0 Creative).
  - Background Look 3 "bold": one dominant color per scene. Color script in `src/whatif/look/colorScript.ts`.
  - Sam is a new character (2 options in `sam-options.html`, same skeleton as Mochi). Option 2 "Bucket" chosen: vermilion round head, cream bucket hat, cobalt varsity bomber.
  - Option 1 had a mustard shirt, which is Iflord's signature color, so it was avoided.
  - Sam is a rig "skin" on Mochi's skeleton. Source: `~/Desktop/Remnas Video/source/sam/`.
- Build:
  - Code: `src/whatif/` (DevLook look tests). Pages: `whatif-scripts.html`, `background-looks.html`.
  - 7 places (beach, rooftop, bedroom x3 lights, balcony, night market, bus, café) in `src/whatif/look/places/`, dev compositions `Dev<Place>`. Stills in `~/Desktop/Remnas Video/looks/places/`.
  - Composition `RemnasWhatIf` (`src/whatif/WhatIfVideo.tsx`, `scenes/act1-3.tsx`).
  - Rule: a DAY change is a hard cut.
  - Crowd extras have many dark round heads. Check that they do not read like the reference channels' black-head style.
  - Sam rig verified (skin "sam", 9 expressions, sunglasses, `SamInWorld`). Acts 1 to 3 were built by 3 parallel agents.
  - The user paused the work on 2026-11-17 at about 20:00. Resume notes were in `~/Desktop/Remnas Video/TIEN-DO.md`.
  - First full render (74.8 s) on 2026-11-17 20:45: `remnas-whatif-FREE-VOICE-PREVIEW.mp4`. Known fixes: Day 24 white haze on Mochi / Sam, cut-off menu tag at the market counter right edge, rain glints on Mochi's head on the bus, 143 MB file (grain).
- Audio:
  - 73.6 s with `VOICE_RATE` 1.1. Laura's `[whispers]` tag gave no whisper (`[sighs]` and `[laughs]` worked). Many new SFX and a new shutter.
  - 2026-11-18 about 11:00: the user picked music option C (ukulele, then strings, then piano).
  - Music decision changed later on 2026-11-18: a scene-timed score made with Eleven Music (Starter plan), mixed into the file (not in the app).
    - Structure: playful comedy, near-silence drop at Day 19, warm guitar on Sam's reply, piano peak at Day 30, bright end.
    - 3 options as half-size previews in `~/Desktop/Remnas Video/music-options/`.
  - Eleven Music Starter terms (checked): online commercial use OK, no attribution, no streaming release of the track alone. (An earlier plan was to add music in the app when posting, from the TikTok Commercial Music Library.)
  - 2026-11-18: the user bought ElevenLabs Starter. The What-if voice-over was regenerated on the paid tier (no watermark), 75.9 s.
    - Laura still does not whisper, even with `[whispering softly]` (only 3 dB quieter). Accepted.
    - Command: `yarn tts:whatif --tier paid --refresh`. Free backups are in `out/tts/*FREE-backup*`.
  - 3 visual fixes done (market steam + menu tag, bus glints).
- Final: `~/Desktop/Remnas Video/remnas-whatif-FINAL.mp4` (no watermark verified). Music about 13 dB under the voice, drop at Day 19 very quiet, peak -2.6 dBFS. Commits `5d4aee7`, `d84948b`, `ea0a99c` on `feature/animated-short` (not pushed, no PR).
- Upload kit: `~/Desktop/Remnas Video/upload-kit.md` (captions, UTM links, posting checklist including the TikTok AI label and "Your brand").
- 2026-11-18: the user approved the video as it is, then published it on TikTok and YouTube Shorts. The plan was to check 48 h metrics.
- Result: episode 1 (76 s) got about 1.2k views (the reason for a shorter episode 2).

## Reference analysis: TikTok @you.versus.world (2026-11-18)

- Analysed at the user's request as a format reference.
- 36 videos, 12 series of 3 parts, 58.7K followers, 1M likes. Top: Red Rain P1 1.2M and P2 1.3M.
- Made with an AI video tool. The owner sells a $24.99 course at gettoonwise.com (first video 2026-10-29, 4 accounts, about 40M views). The owner earns from TikTok Creator Rewards, so every video is 111 to 173 s.
- Script template: hook "In 100 days, X", then the rules of the threat, then "$1M and 100 days", then 5 to 7 purchases with exact $ and a HUD (day counter + money counter), then Day 100, then the twist "you're safe… or so you think", then an A/B dilemma where both are risky, then a comment vote. The next part opens with "N% of you voted".
- Part 2 often gets more views than Part 1. Part 3 (happy ending, no cliffhanger) gets the least.
- Tool question: the user was unsure. Budget under $20 per month. ChatGPT Plus ends about 2026-11-22. They considered Higgsfield.
  - Advice: Remotion + ElevenLabs Starter (already paid), no AI video tool yet. Maybe Google AI Pro ($19.99) for a few hero shots after a pilot series.

## Series "The Screenshot Files" (2026-11-19)

- The user picked story A (Welcome Week, students). Part 1 scripts: V1 "The Clash" (about 99 s) and V2 "The Rooftop Poster" (about 111 s, the assistant's pick). Page: `~/Desktop/Remnas Video/welcome-week-scripts.html`.
- Chosen on 2026-11-19: V2, series name "The Screenshot Files".
  - The rule "pick 3 events" matches the Free plan (3 scans per week, `SCAN_LIMIT_FREE_PER_WEEK`).
- Each episode gets an English cut (YouTube Shorts, global) and a Vietnamese cut rewritten for a Vietnamese setting (TikTok, because TikTok shows uploads mostly to Vietnamese viewers).
  - Goal of the Vietnamese cut: get Vietnamese users to install.
  - The app's Vietnamese localization was done by another agent. The video work covers only the videos.
- Build state on 2026-11-19: worktree `~/MyApps/Remna-worktrees/animated-short`, branch `feature/screenshot-files` from `feature/animated-short`.
  - Framework `src/series/` (types, timeline, context with `useEpisode` / `useT`, `ui/Hud`, `ui/Captions`, `ui/AppClip` placeholder, audio, `SeriesVideo`). Compositions are `SF-<ep>-<lang>`. A language without voice gets "-draft" using the English voice.
  - Episode `src/series/ep1p1/`: `beats.ts`, `copy.en.json`, `copy.vi.json`, `vo-data.en.json` (Laura, 96.9 s), `vo-data.vi.json` (Nhật Phong `6adFm46eyy74snVn6YrT`, library voice, stability 0.5).
  - Script: `scripts/tts-series.mjs --episode ep1p1 --lang en|vi`.
  - Manrope now loads the Vietnamese subset (`src/theme.ts`). DM Sans has no Vietnamese glyphs.
  - Scenes were split in 3 groups built by subagents: `scenes/campus`, `scenes/dorm`, `scenes/week`.
  - Vietnamese voice samples: `~/Desktop/Remnas Video/voice-samples-vi.html`.
- 2026-11-19 09:50: all 17 scenes built. First full renders `ep1-part1-EN-preview.mp4` (96.9 s) and `-VI-preview.mp4` (95.7 s), about 190 MB each, no music, `AppClip` placeholders. Open: real app clips, music, extras use the Sam rig with a hue filter (they still wear Sam's bucket hat), file size.
- User feedback on preview v1 (applied):
  - The "roll" line became "high school exam notes" (not "last year's schedule", because viewers are freshers).
  - The poster line became "Come alone" / "Đến một mình" (the user asked what "Bring the screenshot" means, and it made no sense on a paper poster).
  - Choice A became "go up, alone".
  - The end became "Part two is coming soon" / "Phần hai sắp ra mắt" (no date promise, both cuts).
  - Only the 4 changed lines were re-voiced: `tts-series.mjs --patch roll,door,choice,cta --name fix1`. Preview v2 files: `ep1-part1-EN/VI-preview-v2.mp4`.
  - Lesson: check every story line against the target viewer (freshers have no "last semester") and against physical logic (paper poster vs screenshot) before rendering.
- Later on 2026-11-19: the user found the first preview confusing (no single mystery, weak stakes, Remnas felt like an inserted ad).
  - New script v3, option A "Nobody saw them come down" (`~/Desktop/Remnas Video/screenshot-files-ep1-v3.html`): 2 AM hook, poster "Come alone", one mystery. Remnas only saves time and place to the calendar.
  - A self-aware ad break of about 8 s at about 45%: listing poster to event, chat to task, address to Maps. "You're the only one who remembers." End "Part two coming soon".
  - The user rejected "app finds a hidden detail" (not real).
- v3 review answers, final lines in `screenshot-files-ep1-v3.1.html`:
  - Scene 3 kept as is ("Nobody saw them come down"). The user accepted the self-harm reading risk.
  - Scene 5 "Snap a photo" (paper cannot be screenshotted; the app share accepts jpeg, png, webp).
  - Scene 8 reminder 11:37 p.m. "Ten minutes" (Remnas reminder chips are only none / 10 / 30 / 60 min).
  - Scene 7 "buried under a hundred other messages, nobody remembered the time".
  - Choice B adds "But they already know which room is yours".
  - Vietnamese uses "đêm" for 23:xx. The Vietnamese ad says "việc bạn làm được ngay … Tin nhắn thành task".
  - A full re-voice of EN and VI was needed.
- Voices (2026-11-19): the user asked for a mystery / creepy voice (EN + VI).
  - Samples (eleven_v3, `[whispers]` / `[slowly]` tags, stability 0.5): `voice-samples-mood.html`. Scripts `scripts/voice-samples-mood.mjs`, `scripts/voices-search.mjs`.
  - The Vietnamese library has no real horror voice. Candidates: Viết Linh `QqID1ZB0DTItNxAKGBNW`, Rin Dinh, Dũng Trần, Hiền, Triệu Dương. English: True Crime `tZssYepgGaQmegsMEXjK`, Cedric, Veda Sky, Valory, Ian Cartwell.
  - The API key lacks `user_read`, so credits cannot be checked from scripts.
  - Picked: EN True Crime, VI Viết Linh, both stability 0.5 (`tts-series.mjs --stability 0.5`).
- v3.1 was built as a new episode `src/series/ep1v3` (`ep1p1` kept): copy, beats (per-beat `voiceRate`, ad at 1.25), full voice takes. EN 83.1 s, VI 86.7 s (longer than the 70 s plan; slow horror voices, ad about 14.6 s, not 8 s).
  - Scenes built by 3 subagents: dorm (hook, poster, save, notify), extra (y2019, ad), week (locked, chat, light, choice, cta).
- Preview v3.1 renders (crf 23, about 33 MB each): `screenshot-files/ep1-v3-EN-preview.mp4` and `-VI-preview.mp4`. No music, `AppClip` placeholders (save clip + 3 ad clips). The save clip phone moved to scale 0.78, center y 840 (captions covered it).
- User review of v3.1: VI approved as is. The EN voice was too fast in places (the ad, "Nobody remembered the time. Except you", others).
  - Cause: True Crime reads fast by nature and the video sped it up (1.1, ad 1.25).
  - Fix (VI untouched, still 2602 frames): EN plays at 1.0. Pauses longer than 1 s are cut to 1 s (`EpisodePart.voice` / `SeriesBeat.voice` per language replaces `voiceRate`). `VoLine.silences` comes from `scripts/detect-silences.mjs`, which also moves word starts that the aligner put inside a silence.
  - Ad EN pauses 0.5 s. y2019 re-take "Nobody... saw them... come down" (patch slow1, pauses 0.7 s). Light re-take (patch slow2; its chat take was not slower, so chat keeps the main take and plays at 0.9). EN SFX times moved to the new timing. EN is now 87.1 s.
  - `scripts/print-timeline.mjs` was removed (outdated).
  - Lesson: measure syllables per second per phrase (horror narration is about 4 per second; the approved VI range is 3 to 4.8) before speeding up a voice. A re-take with `[slowly]` adds pauses but often does not slow the words.
- Music for ep1v3: `scripts/music-series.mjs` (Eleven Music `music_v2_5`; plan / generate / mix / levels; cues from the real timeline via esbuild).
  - Score: a p1 mystery bed (stops on the ad freeze), an ad jingle (AD BREAK label, fades on "Okay" / "Rồi"), and a p2 bed (from chat, silent from "But" / "Nhưng", the clip outro returns in cta).
  - The user picked option A (cold electronic synth drone) over B (detuned piano / strings), and the slower jingle "jingle-slow" (about 90 BPM ukulele) over 120 BPM and lounge 76 BPM.
  - `EP1V3.music` points at `public/music/sf-ep1v3-<lang>-a-slow.mp3` (gitignored; clips in `out/music`). About 2,850 music credits spent.
  - Remotion ffmpeg has no afade, limiter or atempo, so those checks are done in JS.
  - Final renders: `~/Desktop/Remnas Video/screenshot-files/ep1-v3-EN-music.mp4` and `-VI-music.mp4`. The mix is about -19 LUFS (YouTube does not turn quiet videos up).

## "What if" episode 2 (interview 2026-11-23)

- Episode 1 (76 s) got about 1.2k views, so the user wanted a shorter episode 2 with a UTM link.
- Length 30 to 35 s. CTA at about 25 s: Laura says it, plus an on-screen label "Link in description" for about 3 s.
- Only YouTube Shorts, English.
- Idea A: "What if every screenshot you took disappeared after 24 hours?"
  - HUD countdown 24:00:00. Mochi races through recipe, café and book (about 2 s each). At 00:00:10 the last one is Sam's invite (concert Saturday). Remnas shares it and creates an event draft (real app screens, 3 to 5 s).
  - End line: "Real life has no timer. That's the problem."
- Remnas is a tool inside the story, not only a soft end.
- Voice Laura (same as ep1). A new Eleven Music score mixed into the file (Starter plan).
- Link: `remnas.app/?utm_source=youtube&utm_medium=video&utm_campaign=whatif2_20261124` (the landing page passes UTM to the Play buttons, see `landing-page.md`).
- Planned publish date: Tuesday 2026-11-24 (the Notion deadline 22/11 had already passed).
- Chosen on 2026-11-23:
  - Script 1 "Countdown" (71 words, about 31 s, hour stamps + one joke per screenshot). Page: `~/Desktop/Remnas Video/04-whatif-ep2/design/whatif2-scripts.html`.
  - Voice-over made with Laura (paid, `yarn tts:whatif2`, `src/whatif2/vo-lines.json`): 40.7 s raw. The user chose speed 1.15x (about 35.5 s). 1.25x sounded "like a rushed ad". The video may end at about 36 to 37 s with cut pauses.
  - Version B (new places). Two background versions were compared as stills: A = ep1 places, B = 5 new places (laundromat, kitchen, kiosk, bookstore, concert; same Bold look and rigs). Code in `src/whatif2/`.
  - Music option A (ukulele + ticking pizzicato, clock drop, strings lift, piano finale), Eleven Music via `scripts/music-whatif2.mjs`. The raw clip was quiet (-37 LUFS) and was boosted 14 dB. File `public/music/whatif2-score.mp3` (= score-a).
- FINAL rendered about 10:45 on 2026-11-23: 38.2 s, 1080x1920, -17 LUFS.
  - File: `~/Desktop/Remnas Video/04-whatif-ep2/final/remnas-whatif2-FINAL.mp4`. Thumbnail `final/whatif2-thumbnail.png` (composition `WhatIf2Thumbnail`). Upload kit `upload-kit-whatif2.md`.
  - Real app screens re-captured with concert data (`public/screens/*-concert.png`, Pixel_10_Pro_XL read-only, `app-capture/VideoShotsCaptureEp2.kt`).
  - Voice CTA at 31.6 s. On-screen CTA pill from about 29.7 to 30.0 s.
  - Code in `src/whatif2` + `scripts/music-whatif2.mjs`. Committed `cb9794b` on 2026-11-23 on branch `feature/screenshot-files` (the worktree folder is still named `animated-short`; not pushed, no PR). The user approved the FINAL.
  - Outputs: MP4, upload kit (title, description with UTM link, hashtags, AI label checklist), thumbnail 1080x1920, pinned comment with the link.
- The user published episode 2 on YouTube Shorts on 2026-11-23, a day before the plan. The UTM campaign still says `whatif2_20261124`.
- Why: test if a shorter What-if gets more views, and if the per-video UTM shows installs.
- Result: stopped on 2026-11-24. About 2,000 views gave 0 traced installs (see `three-week-test.md`).

## Notes

- Never show batch cleanup in a video. The app picks one screenshot.
- Default used (not confirmed): build new videos as compositions inside `marketing/short-video`, reuse the theme, `PhoneFrame`, screens, the "Bold color" look and the Mochi / Sam rigs.
- Use the AVD `Pixel_10_Pro_XL` (read-only copy) for app-screen captures, not `Pixel_10_Pro`.
- Tool advice of 2026-11-23: HyperFrames for new videos (its style-sampling has explainer styles that fit a long channel). Remotion only to finish the Mochi series (see `youtube-long-channel.md`).
