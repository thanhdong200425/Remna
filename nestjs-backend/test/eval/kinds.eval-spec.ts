import type { ConfigService } from '@nestjs/config';
import { config } from 'dotenv';
import { LangChainAnalysisAgent } from '../../src/analysis/analysis-agent.service';
import {
  type AgentExtraction,
  type AnalysisKind,
  detectedKindsOf,
} from '../../src/analysis/analysis.schemas';
import { CalendarDraftService } from '../../src/calendar/calendar-draft.service';
import { VocabularyDraftService } from '../../src/vocabulary/vocabulary-draft.service';
import {
  type EventExpectation,
  type KindCase,
  type WordExpectation,
  kindCases,
} from './kind-cases';
import { renderPng } from './render';

/**
 * Measures the real model on the synthetic screenshots of `kind-cases.ts`.
 *
 * It checks two things. First the kinds: which kind the model chooses, which
 * other kinds it sees, and what a forced extraction finds. Then the drafts:
 * the title, date, times and place of an event, and the word, its definition
 * and its sentence. A draft is built with the same services as in the app, so
 * the check reads what the user would see.
 *
 * Run it with `yarn eval:kinds`. It is not part of `yarn verify`: one run makes
 * about 36 Gemini calls with the API key of `.env`. Run it before and after a
 * change to the extraction prompt or to the model, and compare the numbers.
 * The report ends with the text of every draft, because a number does not show
 * if a definition reads well.
 *
 * `EVAL_ONLY` runs only the cases whose name contains one of its values, for
 * example `EVAL_ONLY="english club,flashcard"`. The model does not answer the
 * same way every time, so a case that failed once is worth a few runs of its
 * own.
 *
 * The calls run one after another, `EVAL_CALLS_PER_MINUTE` at most (default
 * 10). A Gemini key with a low rate limit answers 429 above its limit, and a
 * 429 would be counted as a wrong answer.
 */
config({ quiet: true });

/** Monday. Every date in `kind-cases.ts` is written for this moment. */
const context = {
  now: '2026-10-12T09:00:00+07:00',
  timeZone: 'Asia/Ho_Chi_Minh',
  locale: 'en-VN',
};

const CALLS_PER_MINUTE = Number(process.env.EVAL_CALLS_PER_MINUTE ?? 10);
const CALL_GAP_MS = 60_000 / CALLS_PER_MINUTE;

const calendarDrafts = new CalendarDraftService();
const vocabularyDrafts = new VocabularyDraftService();

let lastCallAt = 0;

/** Waits until the next model call can start. */
async function nextCallSlot(): Promise<void> {
  const wait = lastCallAt + CALL_GAP_MS - Date.now();
  if (wait > 0) await new Promise((resolve) => setTimeout(resolve, wait));
  lastCallAt = Date.now();
}

type KindRow = {
  name: string;
  expected: string;
  chose: string;
  detected: string;
  kindOk: boolean;
  detectedOk: boolean;
  forced: string;
  forcedOk: boolean | null;
};

/** One field of a draft: correct, or what the draft had in its place. */
type Field = { ok: boolean; got: string };

/** `first` is the first analysis. `switch` is a forced extraction. */
type DraftRow = {
  name: string;
  from: 'first' | 'switch';
  fields: Record<string, Field | null>;
  /** The draft as the user reads it, for the end of the report. */
  text: string[];
};

function show(kinds: readonly string[]): string {
  return kinds.length === 0 ? '-' : [...kinds].sort().join('+');
}

function containsOne(text: string | null, accepted: string[]): boolean {
  const lower = (text ?? '').toLocaleLowerCase();
  return accepted.some((part) => lower.includes(part.toLocaleLowerCase()));
}

function exact(got: string | null, expected: string): Field {
  return { ok: got === expected, got: got ?? 'nothing' };
}

function eventRow(
  name: string,
  from: DraftRow['from'],
  extraction: AgentExtraction,
  expected: EventExpectation,
): DraftRow {
  const draft = calendarDrafts.fromExtraction(extraction, context);
  return {
    name,
    from,
    text: [
      `${draft.title ?? '(no title)'} | ${draft.startDate ?? '?'} ${draft.startTime ?? '?'} to ${draft.endDate ?? '?'} ${draft.endTime ?? '?'} | ${draft.location ?? '(no place)'}`,
      ...(draft.warnings.length > 0
        ? [`warnings: ${draft.warnings.join(', ')}`]
        : []),
    ],
    fields: {
      title: {
        ok: containsOne(draft.title, expected.title),
        got: draft.title ?? 'nothing',
      },
      date: exact(draft.startDate, expected.date),
      start: exact(draft.startTime, expected.start),
      end: expected.end ? exact(draft.endTime, expected.end) : null,
      place: expected.place
        ? {
            ok: containsOne(draft.location, expected.place),
            got: draft.location ?? 'nothing',
          }
        : null,
    },
  };
}

function wordRow(
  name: string,
  from: DraftRow['from'],
  extraction: AgentExtraction,
  expected: WordExpectation,
): DraftRow {
  const draft = vocabularyDrafts.fromExtraction(extraction);
  const offered = draft.candidates.map((candidate) => candidate.term);
  const matches = expected.words.map((word) => ({
    word,
    candidate: draft.candidates.find((candidate) =>
      [candidate.term, candidate.surfaceForm].some((form) =>
        form.toLocaleLowerCase().startsWith(word.stem),
      ),
    ),
  }));
  const found = matches.filter((match) => match.candidate);
  const wrongMeaning = found.filter(
    (match) =>
      !containsOne(match.candidate?.definition ?? null, match.word.meaning),
  );

  return {
    name,
    from,
    text: [
      `sentence: ${draft.sourceSentence ?? '(none)'}`,
      ...draft.candidates.map(
        (candidate) =>
          `${candidate.term} (${candidate.partOfSpeech ?? '?'}): ${candidate.definition}`,
      ),
    ],
    fields: {
      word: {
        ok: found.length === matches.length,
        got: offered.join(', '),
      },
      // A word that is not offered has no definition to read.
      definition:
        found.length === 0
          ? null
          : {
              ok: wrongMeaning.length === 0,
              got: wrongMeaning
                .map((match) => match.candidate?.definition ?? '')
                .join(' / '),
            },
      sentence:
        expected.sentence === null
          ? {
              ok: draft.sourceSentence === null,
              got: draft.sourceSentence ?? 'nothing',
            }
          : {
              ok: containsOne(draft.sourceSentence, [expected.sentence]),
              got: draft.sourceSentence ?? 'nothing',
            },
    },
  };
}

/** A draft that could not be built at all: every expected field is wrong. */
function failedRow(
  name: string,
  from: DraftRow['from'],
  fields: string[],
  reason: string,
): DraftRow {
  return {
    name,
    from,
    text: [`no draft: ${reason}`],
    fields: Object.fromEntries(
      fields.map((field) => [field, { ok: false, got: reason }]),
    ),
  };
}

const EVENT_FIELDS = ['title', 'date', 'start', 'end', 'place'];
const WORD_FIELDS = ['word', 'definition', 'sentence'];

type Measured = { kind: KindRow; events: DraftRow[]; words: DraftRow[] };

async function measure(
  agent: LangChainAnalysisAgent,
  item: KindCase,
): Promise<Measured> {
  const bytes = await renderPng(item.screen);
  const kind: KindRow = {
    name: item.name,
    expected: show(item.kinds),
    chose: 'error',
    detected: 'error',
    kindOk: false,
    detectedOk: false,
    forced: '',
    forcedOk: null,
  };
  const events: DraftRow[] = [];
  const words: DraftRow[] = [];

  const read = (
    from: DraftRow['from'],
    wanted: AnalysisKind,
    extraction: AgentExtraction | null,
  ): void => {
    const got = extraction?.kind ?? 'error';
    if (wanted === 'calendar' && item.event) {
      try {
        if (!extraction || got !== 'calendar') throw new Error(`got ${got}`);
        events.push(eventRow(item.name, from, extraction, item.event));
      } catch (error) {
        events.push(
          failedRow(item.name, from, EVENT_FIELDS, (error as Error).message),
        );
      }
    }
    if (wanted === 'vocabulary' && item.word) {
      try {
        if (!extraction || got !== 'vocabulary') throw new Error(`got ${got}`);
        words.push(wordRow(item.name, from, extraction, item.word));
      } catch (error) {
        words.push(
          failedRow(item.name, from, WORD_FIELDS, (error as Error).message),
        );
      }
    }
  };

  // 1. The first analysis: the model chooses the kind.
  let first: AgentExtraction | null = null;
  try {
    await nextCallSlot();
    first = (await agent.analyze(bytes, 'image/png', context)).extraction;
    const detected: AnalysisKind[] = detectedKindsOf(first);
    kind.chose = first.kind;
    kind.detected = show(detected);
    kind.kindOk =
      item.kinds.length === 0
        ? first.kind === 'unsupported'
        : item.kinds.some((expected) => expected === first?.kind);
    kind.detectedOk = show(detected) === show(item.kinds);
  } catch {
    // Counted as a wrong answer. The row keeps `error`.
  }
  const chosen = first && first.kind !== 'unsupported' ? first.kind : null;
  if (chosen) read('first', chosen, first);

  // 2. Forced extractions, as a switch does. A screenshot with two kinds is
  //    read once for each kind, so both directions of a switch are checked,
  //    also the one the model did not need this time. A screenshot with no
  //    event is asked for an event, and must answer "nothing found".
  const forcedKinds: AnalysisKind[] =
    item.kinds.length === 2 ? item.kinds : item.noEvent ? ['calendar'] : [];
  const wantFound = !item.noEvent;
  const answers: string[] = [];
  for (const forcedKind of forcedKinds) {
    let forced: AgentExtraction | null = null;
    try {
      await nextCallSlot();
      forced = (await agent.analyzeAs(forcedKind, bytes, 'image/png', context))
        .extraction;
    } catch {
      // Counted as a wrong answer below.
    }
    const found = forced?.kind === forcedKind;
    answers.push(
      `${forcedKind}: want ${wantFound ? 'found' : 'none'}, got ${
        forced ? (found ? 'found' : forced.kind) : 'error'
      }`,
    );
    kind.forcedOk =
      (kind.forcedOk ?? true) && forced !== null && found === wantFound;
    if (wantFound) read('switch', forcedKind, forced);
  }
  kind.forced = answers.join('; ');

  return { kind, events, words };
}

function mark(ok: boolean | null): string {
  return ok === null ? '  ' : ok ? 'ok' : 'NO';
}

function count<T>(list: T[], pick: (row: T) => boolean): string {
  return `${list.filter(pick).length} of ${list.length}`;
}

function draftTable(title: string, fields: string[], rows: DraftRow[]): string {
  const cell = (field: Field | null | undefined): string =>
    field == null ? '-' : field.ok ? 'ok' : `NO (${field.got})`;
  const fieldRows = (field: string): DraftRow[] =>
    rows.filter((row) => row.fields[field] != null);

  return [
    title,
    ...rows.map((row) =>
      [
        row.name.padEnd(24),
        row.from.padEnd(6),
        ...fields.map((field) => `${field}: ${cell(row.fields[field])}`),
      ].join(' | '),
    ),
    '',
    ...fields.map(
      (field) =>
        `Correct ${field}:`.padEnd(24) +
        count(fieldRows(field), (row) => row.fields[field]?.ok === true),
    ),
    'Drafts with no mistake:'.padEnd(24) +
      count(rows, (row) =>
        Object.values(row.fields).every((field) => field?.ok !== false),
      ),
    '',
  ].join('\n');
}

function draftTexts(title: string, rows: DraftRow[]): string {
  return [
    title,
    ...rows.flatMap((row) => [
      `${row.name} (${row.from})`,
      ...row.text.map((line) => `    ${line}`),
    ]),
    '',
  ].join('\n');
}

function report(model: string, measured: Measured[]): string {
  const kinds = measured.map((entry) => entry.kind);
  const forced = kinds.filter((row) => row.forcedOk !== null);
  const events = measured.flatMap((entry) => entry.events);
  const words = measured.flatMap((entry) => entry.words);

  return [
    '',
    `Model: ${model}`,
    '',
    'Kinds',
    [
      'case'.padEnd(24),
      'expected'.padEnd(20),
      'chosen kind'.padEnd(16),
      'all kinds seen'.padEnd(24),
      'forced kind',
    ].join(' | '),
    ...kinds.map((row) =>
      [
        row.name.padEnd(24),
        row.expected.padEnd(20),
        `${row.chose} ${mark(row.kindOk)}`.padEnd(16),
        `${row.detected} ${mark(row.detectedOk)}`.padEnd(24),
        `${row.forced} ${mark(row.forcedOk)}`,
      ].join(' | '),
    ),
    '',
    `Correct chosen kind:  ${count(kinds, (row) => row.kindOk)}`,
    `Correct kinds seen:   ${count(kinds, (row) => row.detectedOk)}`,
    `Correct forced kind:  ${count(forced, (row) => row.forcedOk === true)}`,
    '',
    draftTable('Event drafts', EVENT_FIELDS, events),
    draftTable('Word drafts', WORD_FIELDS, words),
    draftTexts('What the event drafts say', events),
    draftTexts('What the word drafts say', words),
  ].join('\n');
}

describe('Kind detection and drafts (real model)', () => {
  jest.setTimeout(20 * 60 * 1_000);

  it('reports what the model finds in a screenshot and how good the drafts are', async () => {
    const agent = new LangChainAnalysisAgent({
      get: (key: string) => process.env[key],
    } as unknown as ConfigService);

    const only = (process.env.EVAL_ONLY ?? '')
      .split(',')
      .map((part) => part.trim())
      .filter(Boolean);
    const measured: Measured[] = [];
    for (const item of kindCases) {
      if (only.length > 0 && !only.some((part) => item.name.includes(part))) {
        continue;
      }
      measured.push(await measure(agent, item));
    }

    process.stdout.write(report(agent.model, measured));

    // This is a measuring tool. It fails only when the model could not be
    // called at all, for example with a missing API key.
    expect(measured.some((entry) => entry.kind.chose !== 'error')).toBe(true);
  });
});
