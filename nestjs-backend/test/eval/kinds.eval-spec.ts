import type { ConfigService } from '@nestjs/config';
import { config } from 'dotenv';
import { LangChainAnalysisAgent } from '../../src/analysis/analysis-agent.service';
import {
  type AgentExtraction,
  type AnalysisContext,
  type AnalysisKind,
  detectedKindsOf,
} from '../../src/analysis/analysis.schemas';
import { CalendarDraftService } from '../../src/calendar/calendar-draft.service';
import { ContactDraftService } from '../../src/contact/contact-draft.service';
import { NoteDraftService } from '../../src/note/note-draft.service';
import { PlaceDraftService } from '../../src/place/place-draft.service';
import { ReminderDraftService } from '../../src/reminder/reminder-draft.service';
import { TaskDraftService } from '../../src/task/task-draft.service';
import { VocabularyDraftService } from '../../src/vocabulary/vocabulary-draft.service';
import {
  type ContactExpectation,
  type EventExpectation,
  type KindCase,
  type NoteExpectation,
  type PlaceExpectation,
  type ReminderExpectation,
  type TaskExpectation,
  type WordExpectation,
  kindCases,
} from './kind-cases';
import { renderPng } from './render';

/**
 * Measures the real model on the synthetic screenshots of `kind-cases.ts`.
 *
 * It checks two things. First the kinds: which kind the model chooses, which
 * other kinds it sees, and what a forced extraction finds. Then the drafts:
 * the title, date, times and place of an event; the word, its definition and
 * its sentence; the name and address of a place; the name, phones, emails and
 * company of a contact; the title and the due date and time of a task; the
 * title, date and time of a reminder; the title, the copied text and the links
 * of a note. A draft is built with the same services as in the app, so the
 * check reads what the user would see.
 *
 * Run it with `yarn eval:kinds`. It is not part of `yarn verify`: one run makes
 * about 125 provider calls with the API key of `.env`, and takes about 13 minutes. Run it before and after a
 * change to the extraction prompt or to the model, and compare the numbers.
 * The report ends with the text of every draft, because a number does not show
 * if a definition reads well.
 *
 * `EVAL_ONLY` runs only the cases whose name contains one of its values, for
 * example `EVAL_ONLY="english club,flashcard"`. `EVAL_ONLY="vi:"` runs the
 * cases of an app in Vietnamese. The model does not answer the
 * same way every time, so a case that failed once is worth a few runs of its
 * own.
 *
 * The calls run one after another, `EVAL_CALLS_PER_MINUTE` at most (default
 * 10). A provider key with a low rate limit answers 429 above its limit, and a
 * 429 would be counted as a wrong answer.
 */
config({ quiet: true });

/**
 * Monday. Every date in `kind-cases.ts` is written for this moment. A case can
 * set another language; see `contextOf`.
 */
const context = {
  now: '2026-10-12T09:00:00+07:00',
  timeZone: 'Asia/Ho_Chi_Minh',
  locale: 'en-VN',
  language: 'en' as const,
};

/** The context of one case: the shared one, with the language of the case. */
function contextOf(item: KindCase): AnalysisContext {
  return { ...context, language: item.language ?? 'en' };
}

const CALLS_PER_MINUTE = Number(process.env.EVAL_CALLS_PER_MINUTE ?? 10);
const CALL_GAP_MS = 60_000 / CALLS_PER_MINUTE;

const calendarDrafts = new CalendarDraftService();
const vocabularyDrafts = new VocabularyDraftService();
const placeDrafts = new PlaceDraftService();
const contactDrafts = new ContactDraftService();
const taskDrafts = new TaskDraftService();
const reminderDrafts = new ReminderDraftService();
const noteDrafts = new NoteDraftService();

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

/** A list: the text contains one of the parts. A pattern: the text matches it. */
function containsOne(
  text: string | null,
  accepted: string[] | RegExp,
): boolean {
  if (accepted instanceof RegExp) return accepted.test(text ?? '');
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

function placeRow(
  name: string,
  from: DraftRow['from'],
  extraction: AgentExtraction,
  expected: PlaceExpectation,
): DraftRow {
  const draft = placeDrafts.fromExtraction(extraction);
  const first = draft.candidates[0];
  const nameField = (): Field | null => {
    if (expected.name === undefined) return null;
    // `null`: the screenshot gives no name, and the agent must not make one.
    if (expected.name === null) {
      return { ok: first.name === null, got: first.name ?? 'nothing' };
    }
    return {
      ok: containsOne(first.name, expected.name),
      got: first.name ?? 'nothing',
    };
  };

  return {
    name,
    from,
    text: draft.candidates.map(
      (place) =>
        `${place.name ?? '(no name)'} | ${place.address ?? '(no address)'} | ${place.note ?? '(no note)'}`,
    ),
    fields: {
      name: nameField(),
      address: expected.address
        ? {
            ok: containsOne(first.address, expected.address),
            got: first.address ?? 'nothing',
          }
        : null,
      count: expected.count
        ? exact(String(draft.candidates.length), String(expected.count))
        : null,
    },
  };
}

function digits(text: string): string {
  return text.replace(/\D/g, '');
}

function contactRow(
  name: string,
  from: DraftRow['from'],
  extraction: AgentExtraction,
  expected: ContactExpectation,
): DraftRow {
  const draft = contactDrafts.fromExtraction(extraction);
  const first = draft.candidates[0];
  const phones = first.phones.map(digits);
  const emails = first.emails.map((email) => email.toLocaleLowerCase());

  return {
    name,
    from,
    text: draft.candidates.map(
      (contact) =>
        `${contact.name} | ${contact.company ?? '(no company)'} | ${contact.jobTitle ?? '(no job title)'} | ${contact.phones.join(', ') || '(no phone)'} | ${contact.emails.join(', ') || '(no email)'}`,
    ),
    fields: {
      name: {
        ok: containsOne(first.name, expected.name),
        got: first.name ?? 'nothing',
      },
      // One wrong digit makes the number useless, so every digit must match.
      phone: expected.phones
        ? {
            ok: expected.phones.every((phone) => phones.includes(phone)),
            got: first.phones.join(', ') || 'nothing',
          }
        : null,
      email: expected.emails
        ? {
            ok: expected.emails.every((email) => emails.includes(email)),
            got: first.emails.join(', ') || 'nothing',
          }
        : null,
      company: expected.company
        ? {
            ok: containsOne(first.company, expected.company),
            got: first.company ?? 'nothing',
          }
        : null,
      count: expected.count
        ? exact(String(draft.candidates.length), String(expected.count))
        : null,
    },
  };
}

/** `undefined`: not checked. `null`: the draft must have no value. */
function optionalExact(
  got: string | null,
  expected: string | null | undefined,
): Field | null {
  if (expected === undefined) return null;
  if (expected === null) return { ok: got === null, got: got ?? 'nothing' };
  return exact(got, expected);
}

function taskRow(
  name: string,
  from: DraftRow['from'],
  extraction: AgentExtraction,
  expected: TaskExpectation,
): DraftRow {
  const draft = taskDrafts.fromExtraction(extraction, context);
  const first = draft.candidates[0];

  return {
    name,
    from,
    text: draft.candidates.map(
      (task) =>
        `${task.title ?? '(no title)'} | due ${task.dueDate ?? '-'} ${task.dueTime ?? ''} | ${task.note ?? '(no note)'}`,
    ),
    fields: {
      title: {
        ok: containsOne(first.title, expected.title),
        got: first.title ?? 'nothing',
      },
      dueDate: optionalExact(first.dueDate, expected.dueDate),
      dueTime: optionalExact(first.dueTime, expected.dueTime),
      count: expected.count
        ? exact(String(draft.candidates.length), String(expected.count))
        : null,
    },
  };
}

function reminderRow(
  name: string,
  from: DraftRow['from'],
  extraction: AgentExtraction,
  expected: ReminderExpectation,
): DraftRow {
  const draft = reminderDrafts.fromExtraction(extraction, context);
  const first = draft.candidates[0];

  return {
    name,
    from,
    text: draft.candidates.map(
      (reminder) =>
        `${reminder.title ?? '(no title)'} | ${reminder.date ?? '?'} ${reminder.time ?? '?'} | ${reminder.note ?? '(no note)'}`,
    ),
    fields: {
      title: {
        ok: containsOne(first.title, expected.title),
        got: first.title ?? 'nothing',
      },
      date: exact(first.date, expected.date),
      time: exact(first.time, expected.time),
      count: expected.count
        ? exact(String(draft.candidates.length), String(expected.count))
        : null,
    },
  };
}

/** The text with one space for every run of spaces and line ends. */
function oneLine(text: string): string {
  return text.replace(/\s+/g, ' ').trim();
}

function noteRow(
  name: string,
  from: DraftRow['from'],
  extraction: AgentExtraction,
  expected: NoteExpectation,
): DraftRow {
  const draft = noteDrafts.fromExtraction(extraction);
  const text = oneLine(draft.text ?? '');
  const missing = (expected.text ?? []).filter(
    (part) => !text.includes(oneLine(part)),
  );
  const unwanted = (expected.without ?? []).filter((part) =>
    text.includes(oneLine(part)),
  );
  const links = draft.links.join(', ');

  return {
    name,
    from,
    text: [
      `${draft.title ?? '(no title)'} | ${links || '(no link)'} | ${(draft.text ?? '').length} characters`,
      ...(draft.text ?? '(no text)').split('\n').slice(0, 12),
    ],
    fields: {
      title: expected.title
        ? {
            ok: containsOne(draft.title, expected.title),
            got: draft.title ?? 'nothing',
          }
        : null,
      // Letter for letter: a note copies the text, and code or a password is
      // of no use with one wrong sign.
      text: expected.text
        ? { ok: missing.length === 0, got: `missing: ${missing.join(' / ')}` }
        : null,
      without: expected.without
        ? { ok: unwanted.length === 0, got: `has: ${unwanted.join(' / ')}` }
        : null,
      links: expected.links
        ? { ok: links === expected.links.join(', '), got: links || 'nothing' }
        : null,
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

/** The fields the report shows for a draft of each kind. */
const FIELDS: Record<AnalysisKind, string[]> = {
  calendar: ['title', 'date', 'start', 'end', 'place'],
  vocabulary: ['word', 'definition', 'sentence'],
  place: ['name', 'address', 'count'],
  contact: ['name', 'phone', 'email', 'company', 'count'],
  task: ['title', 'dueDate', 'dueTime', 'count'],
  reminder: ['title', 'date', 'time', 'count'],
  note: ['title', 'text', 'without', 'links'],
};

type Measured = { kind: KindRow; drafts: Record<AnalysisKind, DraftRow[]> };

/** Builds the draft row of one kind, or null when the case expects no draft of it. */
function rowBuilder(
  item: KindCase,
  kind: AnalysisKind,
  from: DraftRow['from'],
): ((extraction: AgentExtraction) => DraftRow) | null {
  const { event, word, place, contact, task, reminder, note } = item;
  if (kind === 'calendar' && event) {
    return (extraction) => eventRow(item.name, from, extraction, event);
  }
  if (kind === 'vocabulary' && word) {
    return (extraction) => wordRow(item.name, from, extraction, word);
  }
  if (kind === 'place' && place) {
    return (extraction) => placeRow(item.name, from, extraction, place);
  }
  if (kind === 'contact' && contact) {
    return (extraction) => contactRow(item.name, from, extraction, contact);
  }
  if (kind === 'task' && task) {
    return (extraction) => taskRow(item.name, from, extraction, task);
  }
  if (kind === 'reminder' && reminder) {
    return (extraction) => reminderRow(item.name, from, extraction, reminder);
  }
  if (kind === 'note' && note) {
    return (extraction) => noteRow(item.name, from, extraction, note);
  }
  return null;
}

async function measure(
  agent: LangChainAnalysisAgent,
  item: KindCase,
): Promise<Measured> {
  const bytes = await renderPng(item.screen);
  const caseContext = contextOf(item);
  const kind: KindRow = {
    name: item.name,
    expected: item.first
      ? `${show(item.kinds)}, first ${item.first}`
      : show(item.kinds),
    chose: 'error',
    detected: 'error',
    kindOk: false,
    detectedOk: false,
    forced: '',
    forcedOk: null,
  };
  const drafts: Measured['drafts'] = {
    calendar: [],
    vocabulary: [],
    place: [],
    contact: [],
    task: [],
    reminder: [],
    note: [],
  };

  const read = (
    from: DraftRow['from'],
    wanted: AnalysisKind,
    extraction: AgentExtraction | null,
  ): void => {
    const build = rowBuilder(item, wanted, from);
    if (!build) return;
    const got = extraction?.kind ?? 'error';
    try {
      if (!extraction || got !== wanted) throw new Error(`got ${got}`);
      drafts[wanted].push(build(extraction));
    } catch (error) {
      drafts[wanted].push(
        failedRow(item.name, from, FIELDS[wanted], (error as Error).message),
      );
    }
  };

  // 1. The first analysis: the model chooses the kind.
  let first: AgentExtraction | null = null;
  try {
    await nextCallSlot();
    first = (await agent.analyze(bytes, 'image/png', caseContext)).extraction;
    const detected: AnalysisKind[] = detectedKindsOf(first);
    kind.chose = first.kind;
    kind.detected = show(detected);
    if (item.kinds.length === 0) {
      kind.kindOk = first.kind === 'unsupported';
    } else if (item.first) {
      kind.kindOk = first.kind === item.first;
    } else {
      kind.kindOk = item.kinds.some((expected) => expected === first?.kind);
    }
    kind.detectedOk = show(detected) === show(item.kinds);
  } catch {
    // Counted as a wrong answer. The row keeps `error`.
  }
  const chosen = first && first.kind !== 'unsupported' ? first.kind : null;
  if (chosen) read('first', chosen, first);

  // 2. Forced extractions, as a switch does. A screenshot with two kinds is
  //    read once for each kind, so both directions of a switch are checked,
  //    also the one the model did not need this time. A kind in `found` is
  //    one the model does not list, and a switch must still give a draft. A
  //    kind in `absent` is asked for where there is none, and must answer
  //    "nothing found".
  const wanted: AnalysisKind[] = [...item.kinds, ...(item.found ?? [])];
  const forcedKinds: AnalysisKind[] = [
    ...(item.kinds.length >= 2 ? item.kinds : []),
    ...(item.found ?? []),
    ...(item.absent ?? []),
  ];
  const answers: string[] = [];
  for (const forcedKind of forcedKinds) {
    const wantFound = wanted.includes(forcedKind);
    let forced: AgentExtraction | null = null;
    try {
      await nextCallSlot();
      forced = (
        await agent.analyzeAs(forcedKind, bytes, 'image/png', caseContext)
      ).extraction;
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

  return { kind, drafts };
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
        row.name.padEnd(28),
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
  const rows = (wanted: AnalysisKind): DraftRow[] =>
    measured.flatMap((entry) => entry.drafts[wanted]);

  return [
    '',
    `Model: ${model}`,
    '',
    'Kinds',
    [
      'case'.padEnd(28),
      'expected'.padEnd(34),
      'chosen kind'.padEnd(16),
      'all kinds seen'.padEnd(24),
      'forced kind',
    ].join(' | '),
    ...kinds.map((row) =>
      [
        row.name.padEnd(28),
        row.expected.padEnd(34),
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
    draftTable('Event drafts', FIELDS.calendar, rows('calendar')),
    draftTable('Word drafts', FIELDS.vocabulary, rows('vocabulary')),
    draftTable('Place drafts', FIELDS.place, rows('place')),
    draftTable('Contact drafts', FIELDS.contact, rows('contact')),
    draftTable('Task drafts', FIELDS.task, rows('task')),
    draftTable('Reminder drafts', FIELDS.reminder, rows('reminder')),
    draftTable('Note drafts', FIELDS.note, rows('note')),
    draftTexts('What the event drafts say', rows('calendar')),
    draftTexts('What the word drafts say', rows('vocabulary')),
    draftTexts('What the place drafts say', rows('place')),
    draftTexts('What the contact drafts say', rows('contact')),
    draftTexts('What the task drafts say', rows('task')),
    draftTexts('What the reminder drafts say', rows('reminder')),
    draftTexts('What the note drafts say', rows('note')),
  ].join('\n');
}

describe('Kind detection and drafts (real model)', () => {
  // A run makes about 125 calls, 10 per minute at most. A slow call can take
  // two minutes, so the limit is far above the usual 13 minutes.
  jest.setTimeout(70 * 60 * 1_000);

  it('reports what the model finds in a screenshot and how good the drafts are', async () => {
    const agent = new LangChainAnalysisAgent({
      get: (key: string) =>
        key === 'AI_FALLBACK_ENABLED'
          ? process.env[key] !== 'false'
          : process.env[key],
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
