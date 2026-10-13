import { InvalidAgentOutputError } from '../analysis/analysis-agent.service';
import type { AgentExtraction } from '../analysis/analysis.schemas';
import { NoteDraftService } from './note-draft.service';
import {
  NOTE_LINK_LIMIT,
  NOTE_TEXT_LIMIT,
  isLink,
  withScheme,
} from './note.schemas';

const extraction = (
  overrides: Partial<AgentExtraction> = {},
): AgentExtraction => ({
  kind: 'note',
  alternativeKinds: [],
  unsupportedReason: null,
  unsupportedMessage: null,
  title: null,
  startDate: null,
  startTime: null,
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
  noteTitle: 'Overnight oats',
  noteText: '½ cup oats\n½ cup milk',
  noteLinks: ['example.com/overnight-oats'],
  ...overrides,
});

const responseOf = (run: () => unknown): unknown => {
  try {
    run();
  } catch (error) {
    return (error as { response: { code: string; fieldErrors: unknown } })
      .response;
  }
  throw new Error('The call did not throw.');
};

describe('isLink', () => {
  it.each([
    'example.com/overnight-oats',
    'https://youtu.be/dQw4w9WgXcQ?t=3',
    'HTTP://Example.COM',
    'www.example.co.uk/a/b#part',
    'example.com:8080/path',
    'bücher.example/straße',
    'en.wikipedia.org/wiki/Mercury_(planet)',
  ])('accepts %s', (value) => {
    expect(isLink(value)).toBe(true);
  });

  // The app opens a saved link, so only a web link can pass. The text comes
  // from a screenshot that another person may have written.
  it.each([
    'javascript:alert(1)',
    'intent://scan/#Intent;scheme=zxing;end',
    'file:///sdcard/a.html',
    'content://com.android.contacts/contacts/1',
    'ftp://example.com/file',
    'mailto:anna@example.com',
    'tel:+84905550101',
    'https://google.com@evil.example/login',
    'https://user:pass@example.com',
    'example.com/a b',
    'example.com/a\nb',
    'example.com/a\u0000b',
    'localhost',
    'overnight oats',
    'https://',
    '',
  ])('refuses %j', (value) => {
    expect(isLink(value)).toBe(false);
  });

  it('counts the length with the scheme', () => {
    const path = 'a'.repeat(NOTE_LINK_LIMIT - 'https://example.com/'.length);

    expect(isLink(`example.com/${path}`)).toBe(true);
    expect(isLink(`example.com/${path}a`)).toBe(false);
  });
});

describe('withScheme', () => {
  it('adds https to a link with no scheme, and keeps a scheme', () => {
    expect(withScheme('example.com/a')).toBe('https://example.com/a');
    expect(withScheme('http://example.com')).toBe('http://example.com');
    expect(withScheme('HTTPS://example.com')).toBe('HTTPS://example.com');
  });
});

describe(NoteDraftService.name, () => {
  const service = new NoteDraftService();

  it('keeps the title, the text with its line breaks, and the links', () => {
    expect(service.fromExtraction(extraction())).toEqual({
      title: 'Overnight oats',
      text: '½ cup oats\n½ cup milk',
      links: ['https://example.com/overnight-oats'],
    });
  });

  it('keeps a note with only a text, and one with only a link', () => {
    expect(
      service.fromExtraction(extraction({ noteTitle: null, noteLinks: [] })),
    ).toEqual({ title: null, text: '½ cup oats\n½ cup milk', links: [] });
    expect(service.fromExtraction(extraction({ noteText: ' ' }))).toEqual({
      title: 'Overnight oats',
      text: null,
      links: ['https://example.com/overnight-oats'],
    });
  });

  // A screenshot can hold more text than a note keeps. A refused analysis
  // would give the user nothing.
  it('cuts a text that is too long, and does not refuse it', () => {
    const draft = service.fromExtraction(
      extraction({ noteText: 'a'.repeat(NOTE_TEXT_LIMIT + 500) }),
    );

    expect(draft.text).toHaveLength(NOTE_TEXT_LIMIT);
  });

  // Half of an emoji is not valid text, and PostgreSQL refuses it in JSON.
  it('does not cut in the middle of a character', () => {
    const draft = service.fromExtraction(
      extraction({ noteText: `${'a'.repeat(NOTE_TEXT_LIMIT - 1)}😀 more` }),
    );

    expect(draft.text).toBe('a'.repeat(NOTE_TEXT_LIMIT - 1));
  });

  it('cuts a title that is too long', () => {
    const draft = service.fromExtraction(
      extraction({ noteTitle: 't'.repeat(300) }),
    );

    expect(draft.title).toHaveLength(200);
  });

  it('drops a value that is not a web link', () => {
    const draft = service.fromExtraction(
      extraction({
        noteLinks: [
          'javascript:alert(1)',
          'see the page',
          'https://example.com/a',
        ],
      }),
    );

    expect(draft.links).toEqual(['https://example.com/a']);
  });

  it('removes the mark of a sentence after a link', () => {
    const draft = service.fromExtraction(
      extraction({
        noteLinks: [
          'example.com/a.',
          '(example.com/b)',
          'example.com/c).',
          'en.wikipedia.org/wiki/Mercury_(planet)',
        ],
      }),
    );

    // "(example.com/b" is no link: the bracket in front is not part of a host.
    expect(draft.links).toEqual([
      'https://example.com/a',
      'https://example.com/c',
      'https://en.wikipedia.org/wiki/Mercury_(planet)',
    ]);
  });

  it('keeps each link once, and at most five', () => {
    const draft = service.fromExtraction(
      extraction({
        noteLinks: [
          'example.com/1',
          'https://example.com/1',
          'example.com/2',
          'example.com/3',
          'example.com/4',
          'example.com/5',
          'example.com/6',
        ],
      }),
    );

    expect(draft.links).toEqual([
      'https://example.com/1',
      'https://example.com/2',
      'https://example.com/3',
      'https://example.com/4',
      'https://example.com/5',
    ]);
  });

  it('throws when the note has no text and no link', () => {
    const empty = extraction({ noteText: null, noteLinks: ['not a link'] });

    expect(() => service.fromExtraction(empty)).toThrow(
      InvalidAgentOutputError,
    );
    expect(() => service.assertUsable(empty)).toThrow(InvalidAgentOutputError);
    expect(() => service.assertUsable(extraction())).not.toThrow();
  });

  it('returns the values of a valid body, trimmed and with a scheme', () => {
    expect(
      service.validateItem({
        title: ' Oats ',
        text: ' ½ cup oats\n½ cup milk ',
        links: [' example.com/a ', '', 'https://example.com/a'],
      }),
    ).toEqual({
      title: 'Oats',
      text: '½ cup oats\n½ cup milk',
      links: ['https://example.com/a'],
    });
  });

  it('accepts a body with no title', () => {
    expect(
      service.validateItem({
        title: null,
        text: 'Wi-Fi: lumen2026',
        links: [],
      }),
    ).toEqual({ title: null, text: 'Wi-Fi: lumen2026', links: [] });
  });

  it('rejects a body with no text and no link', () => {
    expect(
      responseOf(() =>
        service.validateItem({ title: 'Oats', text: ' ', links: [' '] }),
      ),
    ).toEqual({
      code: 'INVALID_NOTE_DRAFT',
      message: 'Review the highlighted note fields.',
      fieldErrors: { text: 'Add text or a link.' },
    });
  });

  // The key is the row of the request, so the app can mark that field.
  it('names the row of a value that is not a web link', () => {
    expect(
      responseOf(() =>
        service.validateItem({
          title: null,
          text: null,
          links: ['example.com/a', 'javascript:alert(1)'],
        }),
      ),
    ).toMatchObject({
      fieldErrors: { 'links.1': 'This is not a web link.' },
    });
  });

  it('rejects a body with a missing key or a value that is too long', () => {
    expect(
      responseOf(() => service.validateItem({ title: null, text: 'a' })),
    ).toMatchObject({ code: 'INVALID_NOTE_DRAFT' });
    expect(
      responseOf(() =>
        service.validateItem({
          title: null,
          text: 'a'.repeat(NOTE_TEXT_LIMIT + 1),
          links: [],
        }),
      ),
    ).toMatchObject({ code: 'INVALID_NOTE_DRAFT' });
    expect(
      responseOf(() =>
        service.validateItem({
          title: null,
          text: 'a',
          links: Array.from(
            { length: 6 },
            (_, index) => `example.com/${index}`,
          ),
        }),
      ),
    ).toMatchObject({ code: 'INVALID_NOTE_DRAFT' });
  });
});
