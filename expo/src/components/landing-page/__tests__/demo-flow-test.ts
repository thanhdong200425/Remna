import {
  advanceDemoPlayback,
  createDemoPlayback,
  replayDemoPlayback,
  selectDemoPhase,
  startDemoPlayback,
  toggleDemoPlayback,
} from "@/components/landing-page/demo-flow";

describe("demo flow playback", () => {
  it("autoplays through the overview and stops at ready to save", () => {
    const screenshot = createDemoPlayback(true);
    const analysis = advanceDemoPlayback(screenshot);
    const ready = advanceDemoPlayback(analysis);

    expect(screenshot).toEqual({ phase: 0, playing: true, started: true });
    expect(analysis).toEqual({ phase: 1, playing: true, started: true });
    expect(ready).toEqual({ phase: 2, playing: false, started: true });
    expect(advanceDemoPlayback(ready)).toBe(ready);
  });

  it("adds a vocabulary selection phase before the ready result", () => {
    const screenshot = createDemoPlayback(true);
    const analysis = advanceDemoPlayback(screenshot, 3);
    const selection = advanceDemoPlayback(analysis, 3);
    const ready = advanceDemoPlayback(selection, 3);

    expect(analysis.phase).toBe(1);
    expect(selection).toEqual({ phase: 2, playing: true, started: true });
    expect(ready).toEqual({ phase: 3, playing: false, started: true });
    expect(toggleDemoPlayback(ready, 3)).toEqual({
      phase: 0,
      playing: true,
      started: true,
    });
  });

  it("starts an untouched tab without resetting a tab already in progress", () => {
    const idle = createDemoPlayback();
    const started = startDemoPlayback(idle);

    expect(started).toEqual({ phase: 0, playing: true, started: true });
    expect(startDemoPlayback(advanceDemoPlayback(started))).toEqual({
      phase: 1,
      playing: true,
      started: true,
    });
  });

  it("supports direct selection, pause, resume, and replay", () => {
    const selected = selectDemoPhase(1);
    const playing = toggleDemoPlayback(selected);
    const paused = toggleDemoPlayback(playing);

    expect(selected).toEqual({ phase: 1, playing: false, started: true });
    expect(playing.playing).toBe(true);
    expect(paused.playing).toBe(false);
    expect(replayDemoPlayback()).toEqual({
      phase: 0,
      playing: true,
      started: true,
    });
  });
});
