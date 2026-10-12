import type {
  AnalysisRecord,
  ItemRecord,
} from '../analysis/analysis.repository';
import { AnalysisKind } from '../generated/prisma/client';
import { ReminderDraftService } from './reminder-draft.service';
import { ReminderHandler } from './reminder.handler';

const draft = {
  candidates: [
    { title: 'Call mom', date: '2026-10-12', time: '18:00', note: null },
  ],
  timeZone: 'Asia/Ho_Chi_Minh',
};

const analysis = { id: 'analysis-1', draft } as unknown as AnalysisRecord;

describe(ReminderHandler.name, () => {
  const handler = new ReminderHandler(new ReminderDraftService());

  it('is the handler of the reminder kind', () => {
    expect(handler.kind).toBe(AnalysisKind.REMINDER);
    expect(handler.wireKind).toBe('reminder');
  });

  it('builds the payload from the request body and the draft time zone', () => {
    const built = handler.buildItem(analysis, {
      title: 'Call dad',
      date: '2026-10-13',
      time: '07:30',
      note: 'His birthday',
    });

    expect(built).toEqual({
      externalId: null,
      payload: {
        title: 'Call dad',
        date: '2026-10-13',
        time: '07:30',
        timeZone: 'Asia/Ho_Chi_Minh',
        note: 'His birthday',
      },
    });
  });

  it('rejects a body with no time', () => {
    expect(() =>
      handler.buildItem(analysis, { ...draft.candidates[0], time: null }),
    ).toThrow(expect.objectContaining({ status: 422 }) as Error);
  });

  it('returns the payload and the calendar event id as the item fields', () => {
    const built = handler.buildItem(analysis, draft.candidates[0]);
    const stored = {
      payload: built.payload,
      externalId: null,
    } as unknown as ItemRecord;

    expect(handler.itemFields(stored)).toStrictEqual({
      title: 'Call mom',
      date: '2026-10-12',
      time: '18:00',
      timeZone: 'Asia/Ho_Chi_Minh',
      note: null,
      calendarEventId: null,
    });
  });

  it('reads a stored draft, and refuses one with no reminder', () => {
    expect(handler.parseDraft(draft)).toEqual(draft);
    expect(() =>
      handler.parseDraft({ candidates: [], timeZone: 'UTC' }),
    ).toThrow();
  });
});
