import { finalDemoPhase } from "../demo-flow";
import { type Kind, KINDS, nextKind } from "../kinds";

describe("kinds", () => {
  it("lists the seven kinds in the order of the Android intro", () => {
    expect(KINDS).toEqual([
      "event",
      "word",
      "place",
      "contact",
      "task",
      "reminder",
      "note",
    ]);
  });

  it("moves the hero preview through every kind and back to the first", () => {
    const seen: Kind[] = [KINDS[0]];
    for (let step = 1; step < KINDS.length; step += 1) {
      seen.push(nextKind(seen[seen.length - 1]));
    }

    expect(seen).toEqual([...KINDS]);
    expect(nextKind(seen[seen.length - 1])).toBe(KINDS[0]);
  });

  it("gives only the word demo a step to choose the word", () => {
    expect(KINDS.map(finalDemoPhase)).toEqual([2, 3, 2, 2, 2, 2, 2]);
  });
});
