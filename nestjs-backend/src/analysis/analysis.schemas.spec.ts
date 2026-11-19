import { toJSONSchema } from 'zod';
import {
  type AgentExtraction,
  agentExtractionSchema,
  analysisContextSchema,
  detectedKindsOf,
  dropUnknownReviewFields,
} from './analysis.schemas';

const calendarPayload = {
  kind: 'calendar',
  alternativeKinds: [],
  unsupportedReason: null,
  unsupportedMessage: null,
  title: 'Team planning',
  startDate: '2026-09-02',
  startTime: '09:30',
  endDate: null,
  endTime: null,
  durationMinutes: null,
  timeZone: null,
  location: null,
  notes: null,
  reminderMinutesBeforeStart: null,
  needsReviewFields: [],
  multipleEventsDetected: false,
  allDayDetected: false,
  recurrenceDetected: false,
  sourceSentence: null,
  candidates: [],
  places: [],
  contacts: [],
  tasks: [],
  reminders: [],
  noteTitle: null,
  noteText: null,
  noteLinks: [],
};

const candidate = {
  term: 'skepticism',
  surfaceForm: 'skepticism',
  definition: 'An attitude of doubting whether something is true or useful.',
  partOfSpeech: 'noun',
  pronunciation: '/ˈskɛp.tɪ.sɪ.zəm/',
  example: null,
};

const vocabularyPayload = {
  ...calendarPayload,
  kind: 'vocabulary',
  title: null,
  startDate: null,
  startTime: null,
  sourceSentence: 'The proposal was met with considerable skepticism.',
  candidates: [candidate],
};

describe('agentExtractionSchema', () => {
  it('accepts a calendar, a vocabulary, and an unsupported payload', () => {
    expect(agentExtractionSchema.safeParse(calendarPayload).success).toBe(true);
    expect(agentExtractionSchema.safeParse(vocabularyPayload).success).toBe(
      true,
    );
    expect(
      agentExtractionSchema.safeParse({
        ...calendarPayload,
        kind: 'unsupported',
        unsupportedReason: 'not_supported',
        unsupportedMessage: 'Remnas does not support this screenshot yet.',
        title: null,
        startDate: null,
        startTime: null,
      }).success,
    ).toBe(true);
  });

  // Invented values. The phone number is not real.
  it('accepts a place and a contact payload', () => {
    const empty = {
      ...calendarPayload,
      title: null,
      startDate: null,
      startTime: null,
    };

    expect(
      agentExtractionSchema.safeParse({
        ...empty,
        kind: 'place',
        places: [{ name: 'Cafe Lumen', address: null, note: null }],
      }).success,
    ).toBe(true);
    expect(
      agentExtractionSchema.safeParse({
        ...empty,
        kind: 'contact',
        contacts: [
          {
            name: 'Anna Tran',
            company: null,
            jobTitle: null,
            phones: ['+84 90 555 0101'],
            emails: [],
          },
        ],
      }).success,
    ).toBe(true);
  });

  // The agent may return more text than a note keeps. `NoteDraftService` cuts
  // it, so the schema must not refuse it.
  it('accepts a note payload, also with a text longer than a note keeps', () => {
    const note = {
      ...calendarPayload,
      title: null,
      startDate: null,
      startTime: null,
      kind: 'note',
      noteTitle: 'Overnight oats',
      noteLinks: ['example.com/overnight-oats'],
    };

    expect(
      agentExtractionSchema.safeParse({ ...note, noteText: '½ cup oats' })
        .success,
    ).toBe(true);
    expect(
      agentExtractionSchema.safeParse({ ...note, noteText: 'a'.repeat(6_000) })
        .success,
    ).toBe(true);
    expect(
      agentExtractionSchema.safeParse({ ...note, noteLinks: undefined })
        .success,
    ).toBe(false);
  });

  it('caps places and contacts at five, and phones at three', () => {
    const place = { name: 'Cafe Lumen', address: null, note: null };
    const contact = {
      name: 'Anna Tran',
      company: null,
      jobTitle: null,
      phones: ['090 555 0101'],
      emails: [],
    };

    expect(
      agentExtractionSchema.safeParse({
        ...calendarPayload,
        places: Array.from({ length: 6 }, () => place),
      }).success,
    ).toBe(false);
    expect(
      agentExtractionSchema.safeParse({
        ...calendarPayload,
        contacts: Array.from({ length: 6 }, () => contact),
      }).success,
    ).toBe(false);
    expect(
      agentExtractionSchema.safeParse({
        ...calendarPayload,
        contacts: [
          {
            ...contact,
            phones: Array.from({ length: 4 }, () => '090 555 0101'),
          },
        ],
      }).success,
    ).toBe(false);
  });

  it('caps candidates at four and requires a complete card', () => {
    expect(
      agentExtractionSchema.safeParse({
        ...vocabularyPayload,
        candidates: Array.from({ length: 5 }, () => candidate),
      }).success,
    ).toBe(false);

    expect(
      agentExtractionSchema.safeParse({
        ...vocabularyPayload,
        candidates: [{ ...candidate, definition: '' }],
      }).success,
    ).toBe(false);
  });

  it('accepts a list of other kinds, and only kinds Remnas has', () => {
    expect(
      agentExtractionSchema.safeParse({
        ...calendarPayload,
        alternativeKinds: ['vocabulary', 'place', 'contact'],
      }).success,
    ).toBe(true);
    expect(
      agentExtractionSchema.safeParse({
        ...calendarPayload,
        alternativeKinds: ['recipe'],
      }).success,
    ).toBe(false);
    expect(
      agentExtractionSchema.safeParse({
        ...calendarPayload,
        alternativeKinds: undefined,
      }).success,
    ).toBe(false);
  });

  // Gemini's responseJsonSchema does not support `const`, and a zod
  // discriminated union carries its discriminator on `oneOf` + `const`.
  // Converting this schema to a union would break structured output silently.
  it('converts to JSON Schema without const or oneOf', () => {
    const json = JSON.stringify(toJSONSchema(agentExtractionSchema));

    expect(json).not.toContain('"const"');
    expect(json).not.toContain('"oneOf"');
  });
});

describe('detectedKindsOf', () => {
  const extraction = (
    kind: string,
    alternativeKinds: string[],
  ): AgentExtraction =>
    agentExtractionSchema.parse({ ...calendarPayload, kind, alternativeKinds });

  it('puts the chosen kind first and removes repeats', () => {
    expect(
      detectedKindsOf(extraction('vocabulary', ['calendar', 'vocabulary'])),
    ).toEqual(['vocabulary', 'calendar']);
    expect(detectedKindsOf(extraction('calendar', []))).toEqual(['calendar']);
  });

  it('is empty for an unsupported screenshot', () => {
    expect(detectedKindsOf(extraction('unsupported', ['calendar']))).toEqual(
      [],
    );
  });
});

describe('dropUnknownReviewFields', () => {
  it('keeps calendar fields and drops names of other kinds', () => {
    const repaired = dropUnknownReviewFields({
      ...calendarPayload,
      needsReviewFields: ['startTime', 'phones', 'location', 'word'],
    });
    expect(repaired).toMatchObject({
      needsReviewFields: ['startTime', 'location'],
    });
    expect(agentExtractionSchema.safeParse(repaired).success).toBe(true);
  });

  it('leaves other values for validation to reject', () => {
    expect(dropUnknownReviewFields(null)).toBeNull();
    expect(dropUnknownReviewFields('text')).toBe('text');
    const noList = { kind: 'calendar', needsReviewFields: 'title' };
    expect(dropUnknownReviewFields(noList)).toBe(noList);
  });
});

describe('analysisContextSchema', () => {
  const context = {
    now: '2026-09-01T12:00:00+07:00',
    timeZone: 'Asia/Ho_Chi_Minh',
    locale: 'en-VN',
  };

  // An older app sends no language. It must work as before.
  it('uses English when the language is missing', () => {
    expect(analysisContextSchema.parse(context)).toEqual({
      ...context,
      language: 'en',
    });
  });

  it('keeps Vietnamese and the locale', () => {
    expect(
      analysisContextSchema.parse({ ...context, language: 'vi' }),
    ).toMatchObject({ language: 'vi', locale: 'en-VN' });
  });

  it.each(['fr', 'VI', '', null])('rejects the language %p', (language) => {
    expect(
      analysisContextSchema.safeParse({ ...context, language }).success,
    ).toBe(false);
  });
});
