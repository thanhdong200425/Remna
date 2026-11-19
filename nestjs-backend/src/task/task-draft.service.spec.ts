import { InvalidAgentOutputError } from '../analysis/analysis-agent.service';
import type { AgentExtraction } from '../analysis/analysis.schemas';
import { TaskDraftService } from './task-draft.service';

const context = {
  now: '2026-10-12T09:00:00+07:00',
  timeZone: 'Asia/Ho_Chi_Minh',
  locale: 'en-VN',
  language: 'en' as const,
};

const task = {
  title: 'Send the sales report',
  dueDate: '2026-10-16',
  dueTime: null,
  note: 'Ask Lan for the numbers',
};

const extraction = (
  overrides: Partial<AgentExtraction> = {},
): AgentExtraction => ({
  kind: 'task',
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
  tasks: [task],
  reminders: [],
  noteTitle: null,
  noteText: null,
  noteLinks: [],
  ...overrides,
});

describe(TaskDraftService.name, () => {
  const service = new TaskDraftService();

  it('keeps every task, the main one first, with the time zone of the phone', () => {
    const second = {
      title: 'Buy milk',
      dueDate: null,
      dueTime: null,
      note: null,
    };

    expect(
      service.fromExtraction(extraction({ tasks: [task, second] }), context),
    ).toEqual({ candidates: [task, second], timeZone: 'Asia/Ho_Chi_Minh' });
  });

  it('drops a task with no title, and trims the values', () => {
    const draft = service.fromExtraction(
      extraction({
        tasks: [
          { title: ' ', dueDate: null, dueTime: null, note: 'Soon' },
          { title: ' Buy milk ', dueDate: null, dueTime: null, note: ' ' },
        ],
      }),
      context,
    );

    expect(draft.candidates).toEqual([
      { title: 'Buy milk', dueDate: null, dueTime: null, note: null },
    ]);
  });

  // The user adds a date on the review screen. A time with no date has no day.
  it('drops a date that does not exist, and a time with no date', () => {
    const draft = service.fromExtraction(
      extraction({
        tasks: [
          { title: 'Pay', dueDate: '2026-02-31', dueTime: '17:00', note: null },
        ],
      }),
      context,
    );

    expect(draft.candidates).toEqual([
      { title: 'Pay', dueDate: null, dueTime: null, note: null },
    ]);
  });

  it('drops a task seen before, and keeps at most five', () => {
    const tasks = Array.from({ length: 6 }, (_, index) => ({
      title: `Task ${index}`,
      dueDate: null,
      dueTime: null,
      note: null,
    }));

    const draft = service.fromExtraction(
      extraction({ tasks: [...tasks, { ...tasks[0], title: 'TASK 0' }] }),
      context,
    );

    expect(draft.candidates).toEqual(tasks.slice(0, 5));
  });

  it('throws when no task is usable, so the agent runs again', () => {
    const empty = extraction({
      tasks: [{ title: null, dueDate: null, dueTime: null, note: 'x' }],
    });

    expect(() => service.fromExtraction(empty, context)).toThrow(
      InvalidAgentOutputError,
    );
    expect(() => service.assertUsable(empty)).toThrow(InvalidAgentOutputError);
    expect(() => service.assertUsable(extraction())).not.toThrow();
  });

  it('returns the values of a valid body, trimmed', () => {
    expect(
      service.validateItem({
        title: ' Send the report ',
        dueDate: '2026-10-16',
        dueTime: '17:00',
        note: ' ',
      }),
    ).toEqual({
      title: 'Send the report',
      dueDate: '2026-10-16',
      dueTime: '17:00',
      note: null,
    });
  });

  it.each([
    [
      { title: ' ', dueDate: null, dueTime: null, note: null },
      { title: 'Title is required.' },
    ],
    [
      { title: 'Pay', dueDate: null, dueTime: '17:00', note: null },
      { dueDate: 'Add a due date for this time.' },
    ],
    [
      { title: 'Pay', dueDate: '2026-02-31', dueTime: null, note: null },
      { dueDate: 'This is not a date.' },
    ],
  ])('rejects %o', (body, fieldErrors) => {
    expect.assertions(1);
    try {
      service.validateItem(body);
    } catch (error) {
      expect(error).toMatchObject({
        status: 422,
        response: { code: 'INVALID_TASK_DRAFT', fieldErrors },
      });
    }
  });

  it('rejects a body with a missing key or a bad time', () => {
    expect.assertions(2);
    for (const body of [
      { title: 'Pay', dueDate: null, dueTime: null },
      { title: 'Pay', dueDate: '2026-10-16', dueTime: '25:00', note: null },
    ]) {
      try {
        service.validateItem(body);
      } catch (error) {
        expect(error).toMatchObject({
          status: 422,
          response: { code: 'INVALID_TASK_DRAFT' },
        });
      }
    }
  });
});
