import type {
  AnalysisRecord,
  ItemRecord,
} from '../analysis/analysis.repository';
import { AnalysisKind } from '../generated/prisma/client';
import { TaskDraftService } from './task-draft.service';
import { TaskHandler } from './task.handler';

const draft = {
  candidates: [
    {
      title: 'Send the sales report',
      dueDate: '2026-10-16',
      dueTime: null,
      note: null,
    },
    { title: 'Buy milk', dueDate: null, dueTime: null, note: null },
  ],
  timeZone: 'Asia/Ho_Chi_Minh',
};

const analysis = { id: 'analysis-1', draft } as unknown as AnalysisRecord;

describe(TaskHandler.name, () => {
  const handler = new TaskHandler(new TaskDraftService());

  it('is the handler of the task kind', () => {
    expect(handler.kind).toBe(AnalysisKind.TASK);
    expect(handler.wireKind).toBe('task');
  });

  // The fields come from the request. The time zone comes from the draft.
  it('builds the payload from the request body and the draft time zone', () => {
    const built = handler.buildItem(analysis, {
      title: ' Buy milk ',
      dueDate: '2026-10-13',
      dueTime: '18:00',
      note: ' ',
    });

    expect(built).toEqual({
      externalId: null,
      payload: {
        title: 'Buy milk',
        dueDate: '2026-10-13',
        dueTime: '18:00',
        timeZone: 'Asia/Ho_Chi_Minh',
        note: null,
      },
    });
  });

  it('rejects a body with no title', () => {
    expect(() =>
      handler.buildItem(analysis, {
        title: null,
        dueDate: null,
        dueTime: null,
        note: null,
      }),
    ).toThrow(expect.objectContaining({ status: 422 }) as Error);
  });

  it('returns the payload and the calendar event id as the item fields', () => {
    const built = handler.buildItem(analysis, draft.candidates[0]);
    const stored = {
      payload: built.payload,
      externalId: '42',
    } as unknown as ItemRecord;

    expect(handler.itemFields(stored)).toStrictEqual({
      title: 'Send the sales report',
      dueDate: '2026-10-16',
      dueTime: null,
      timeZone: 'Asia/Ho_Chi_Minh',
      note: null,
      calendarEventId: '42',
    });
  });

  it('reads a stored draft, and refuses one with no task or no time zone', () => {
    expect(handler.parseDraft(draft)).toEqual(draft);
    expect(() =>
      handler.parseDraft({ candidates: [], timeZone: 'UTC' }),
    ).toThrow();
    expect(() =>
      handler.parseDraft({ candidates: draft.candidates }),
    ).toThrow();
  });
});
