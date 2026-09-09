import type { VocabularyCandidate } from "@/types/vocabulary";

export type SentenceSegment =
  | { type: "text"; value: string }
  | { type: "candidate"; value: string; candidate: VocabularyCandidate };

export type SentenceSegmentation = {
  segments: SentenceSegment[];
  unmatched: VocabularyCandidate[];
};

// Deliberately not \p{L}: property escapes are avoidable here, and treating
// "not punctuation and not whitespace" as a word character keeps accented and
// non-Latin scripts working without relying on engine support.
const NON_WORD = /[\s.,;:!?()[\]{}"'“”‘’…—–/\\|@#$%^&*+=<>~`]/;

function isWordCharacter(character: string | undefined): boolean {
  return character !== undefined && !NON_WORD.test(character);
}

type Match = { start: number; end: number; candidate: VocabularyCandidate };

/**
 * The lowercased sentence, plus the index in the original sentence that
 * produced each of its units.
 *
 * Lowercasing is not length-preserving — Turkish "İ" becomes "i" plus a
 * combining dot — so an offset found in the lowered text cannot be used to
 * slice the original. `offsets` maps it back, which keeps every highlight on
 * the characters the reader actually sees.
 */
type FoldedSentence = { text: string; offsets: number[] };

function fold(sentence: string): FoldedSentence {
  let text = "";
  const offsets: number[] = [];
  let index = 0;

  for (const character of sentence) {
    const lowered = character.toLocaleLowerCase();
    for (let unit = 0; unit < lowered.length; unit += 1) offsets.push(index);
    text += lowered;
    index += character.length;
  }
  offsets.push(sentence.length);

  return { text, offsets };
}

/** False when the index falls inside one expanded character, never between two. */
function isCharacterBoundary(folded: FoldedSentence, index: number): boolean {
  return index === 0 || folded.offsets[index] !== folded.offsets[index - 1];
}

function locate(
  folded: FoldedSentence,
  needle: string,
  taken: Match[],
): { start: number; end: number } | null {
  if (needle.length === 0) return null;

  const haystack = folded.text;
  let from = 0;
  while (from <= haystack.length - needle.length) {
    const found = haystack.indexOf(needle, from);
    if (found === -1) return null;
    const after = found + needle.length;

    const wholeWord =
      !isWordCharacter(haystack[found - 1]) &&
      !isWordCharacter(haystack[after]);
    const aligned =
      isCharacterBoundary(folded, found) && isCharacterBoundary(folded, after);
    if (wholeWord && aligned) {
      const start = folded.offsets[found];
      const end = folded.offsets[after];
      const free = !taken.some(
        (match) => start < match.end && end > match.start,
      );
      if (free) return { start, end };
    }

    from = found + 1;
  }
  return null;
}

/**
 * Splits the source sentence so each candidate can be tapped where it appears.
 * Every occurrence is claimed at most once, so two candidates never highlight
 * the same span. A candidate whose surface form is not in the sentence — a
 * typed word, most often — comes back in `unmatched` for the caller to render
 * separately.
 */
export function segmentSentence(
  sentence: string | null,
  candidates: VocabularyCandidate[],
): SentenceSegmentation {
  if (!sentence) return { segments: [], unmatched: [...candidates] };

  const folded = fold(sentence);
  const matches: Match[] = [];
  const unmatched: VocabularyCandidate[] = [];

  for (const candidate of candidates) {
    const found = locate(
      folded,
      candidate.surfaceForm.toLocaleLowerCase(),
      matches,
    );
    if (found) {
      matches.push({ ...found, candidate });
    } else {
      unmatched.push(candidate);
    }
  }

  matches.sort((left, right) => left.start - right.start);

  const segments: SentenceSegment[] = [];
  let cursor = 0;
  for (const match of matches) {
    if (match.start > cursor) {
      segments.push({
        type: "text",
        value: sentence.slice(cursor, match.start),
      });
    }
    segments.push({
      type: "candidate",
      value: sentence.slice(match.start, match.end),
      candidate: match.candidate,
    });
    cursor = match.end;
  }
  if (cursor < sentence.length) {
    segments.push({ type: "text", value: sentence.slice(cursor) });
  }

  return { segments, unmatched };
}
