import { InvalidAgentOutputError } from '../analysis/analysis-agent.service';
import type { AgentExtraction } from '../analysis/analysis.schemas';
import { ReminderDraftService } from './reminder-draft.service';

const context = {
  now: '2026-10-12T09:00:00+07:00',
  timeZone: 'Asia/Ho_Chi_Minh',
  locale: 'en-VN',
  language: 'en' as const,
};

const reminder = {
  title: 'Call mom',
  date: '2026-10-12',
  time: '18:00',
  note: null,
};

const extraction = (
  overrides: Partial<AgentExtraction> = {},
): AgentExtraction => ({
  kind: 'reminder',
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
  reminders: [reminder],
  noteTitle: null,
  noteText: null,
  noteLinks: [],
  ...overrides,
});

describe(ReminderDraftService.name, () => {
  const service = new ReminderDraftService();

  it('keeps every reminder, the main one first, with the time zone of the phone', () => {
    const second = { ...reminder, title: 'Take out the trash', time: '20:00' };

    expect(
      service.fromExtraction(
        extraction({ reminders: [reminder, second] }),
        context,
      ),
    ).toEqual({
      candidates: [reminder, second],
      timeZone: 'Asia/Ho_Chi_Minh',
    });
  });

  // A switch from a task can find no time. The user adds it on the review screen.
  it('keeps a reminder with no date or time, and drops a date that does not exist', () => {
    const draft = service.fromExtraction(
      extraction({
        reminders: [
          { title: ' Pay rent ', date: '2026-02-31', time: null, note: ' ' },
        ],
      }),
      context,
    );

    expect(draft.candidates).toEqual([
      { title: 'Pay rent', date: null, time: null, note: null },
    ]);
  });

  it('drops a reminder with no title or seen before, and keeps at most five', () => {
    const reminders = Array.from({ length: 6 }, (_, index) => ({
      ...reminder,
      title: `Reminder ${index}`,
    }));

    const draft = service.fromExtraction(
      extraction({
        reminders: [
          { ...reminder, title: ' ' },
          ...reminders,
          { ...reminders[0], title: 'REMINDER 0' },
        ],
      }),
      context,
    );

    expect(draft.candidates).toEqual(reminders.slice(0, 5));
  });

  it('throws when no reminder is usable, so the agent runs again', () => {
    const empty = extraction({ reminders: [{ ...reminder, title: null }] });

    expect(() => service.fromExtraction(empty, context)).toThrow(
      InvalidAgentOutputError,
    );
    expect(() => service.assertUsable(empty)).toThrow(InvalidAgentOutputError);
    expect(() => service.assertUsable(extraction())).not.toThrow();
  });

  // The app warns about a time that has passed. The user decides.
  it('returns the values of a valid body, also for a time that has passed', () => {
    expect(
      service.validateItem({
        title: ' Call mom ',
        date: '2020-01-01',
        time: '18:00',
        note: ' ',
      }),
    ).toEqual({
      title: 'Call mom',
      date: '2020-01-01',
      time: '18:00',
      note: null,
    });
  });

  it.each([
    [
      { title: ' ', date: '2026-10-12', time: '18:00', note: null },
      { title: 'Title is required.' },
    ],
    [
      { title: 'Call', date: null, time: null, note: null },
      { date: 'Date is required.', time: 'Time is required.' },
    ],
    [
      { title: 'Call', date: '2026-02-31', time: '18:00', note: null },
      { date: 'This is not a date.' },
    ],
  ])('rejects %o', (body, fieldErrors) => {
    expect.assertions(1);
    try {
      service.validateItem(body);
    } catch (error) {
      expect(error).toMatchObject({
        status: 422,
        response: { code: 'INVALID_REMINDER_DRAFT', fieldErrors },
      });
    }
  });
});
