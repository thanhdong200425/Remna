import { segmentSentence } from "@/lib/candidate-highlighting";
import type { VocabularyCandidate } from "@/types/vocabulary";

const candidate = (
  term: string,
  surfaceForm: string = term,
): VocabularyCandidate => ({
  term,
  surfaceForm,
  definition: `The meaning of ${term}.`,
  partOfSpeech: null,
  pronunciation: null,
  example: null,
  origin: "detected",
});

const sentence = "The proposal was met with considerable skepticism.";

describe(segmentSentence.name, () => {
  it("splits the sentence into text and candidate segments in reading order", () => {
    const { segments, unmatched } = segmentSentence(sentence, [
      candidate("proposal"),
      candidate("skepticism"),
    ]);

    expect(unmatched).toEqual([]);
    expect(segments).toEqual([
      { type: "text", value: "The " },
      {
        type: "candidate",
        value: "proposal",
        candidate: expect.objectContaining({ term: "proposal" }),
      },
      { type: "text", value: " was met with considerable " },
      {
        type: "candidate",
        value: "skepticism",
        candidate: expect.objectContaining({ term: "skepticism" }),
      },
      { type: "text", value: "." },
    ]);
  });

  it("matches case-insensitively while preserving the original casing", () => {
    const { segments } = segmentSentence("Proposal accepted.", [
      candidate("proposal"),
    ]);

    expect(segments[0]).toEqual({
      type: "candidate",
      value: "Proposal",
      candidate: expect.objectContaining({ term: "proposal" }),
    });
  });

  // Lowercasing "İ" yields two characters, so an offset taken from the lowered
  // sentence no longer indexes the original one.
  it("keeps spans aligned when lowercasing changes the sentence length", () => {
    const { segments, unmatched } = segmentSentence(
      "The İstanbul proposal was rejected.",
      [candidate("proposal")],
    );

    expect(unmatched).toEqual([]);
    expect(segments).toEqual([
      { type: "text", value: "The İstanbul " },
      {
        type: "candidate",
        value: "proposal",
        candidate: expect.objectContaining({ term: "proposal" }),
      },
      { type: "text", value: " was rejected." },
    ]);
  });

  it("highlights a candidate whose own surface form lowercases longer", () => {
    const { segments } = segmentSentence("Visiting İstanbul in May.", [
      candidate("Istanbul", "İstanbul"),
    ]);

    expect(segments).toEqual([
      { type: "text", value: "Visiting " },
      {
        type: "candidate",
        value: "İstanbul",
        candidate: expect.objectContaining({ term: "Istanbul" }),
      },
      { type: "text", value: " in May." },
    ]);
  });

  it("matches whole words only, so a longer word is not highlighted inside", () => {
    const { segments } = segmentSentence("The boardroom faced the board.", [
      candidate("board"),
    ]);

    const highlighted = segments.filter(
      (segment) => segment.type === "candidate",
    );
    expect(highlighted).toHaveLength(1);
    expect(segments[0]).toEqual({
      type: "text",
      value: "The boardroom faced the ",
    });
  });

  it("never lets two candidates claim the same occurrence", () => {
    const { segments, unmatched } = segmentSentence("A board and a board.", [
      candidate("board", "board"),
      candidate("plank", "board"),
    ]);

    expect(unmatched).toEqual([]);
    expect(
      segments.filter((segment) => segment.type === "candidate"),
    ).toHaveLength(2);
  });

  it("returns a candidate absent from the sentence as unmatched", () => {
    const { segments, unmatched } = segmentSentence(sentence, [
      candidate("proposal"),
      candidate("serendipity"),
    ]);

    expect(unmatched).toEqual([
      expect.objectContaining({ term: "serendipity" }),
    ]);
    expect(
      segments.filter((segment) => segment.type === "candidate"),
    ).toHaveLength(1);
  });

  it("falls back to unmatched candidates when there is no sentence", () => {
    expect(segmentSentence(null, [candidate("proposal")])).toEqual({
      segments: [],
      unmatched: [expect.objectContaining({ term: "proposal" })],
    });
  });

  it("returns the whole sentence as one text segment with no candidates", () => {
    expect(segmentSentence(sentence, [])).toEqual({
      segments: [{ type: "text", value: sentence }],
      unmatched: [],
    });
  });
});
