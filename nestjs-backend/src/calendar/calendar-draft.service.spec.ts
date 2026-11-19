import { AnalysisApiException } from '../analysis/analysis-api.exception';
import { CalendarDraftService } from './calendar-draft.service';
import type { AgentExtraction } from '../analysis/analysis.schemas';

const completeExtraction = (
  overrides: Partial<AgentExtraction> = {},
): AgentExtraction => ({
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
  ...overrides,
});

describe(CalendarDraftService.name, () => {
  const service = new CalendarDraftService();
  const context = {
    now: '2026-09-01T12:00:00+07:00',
    timeZone: 'Asia/Ho_Chi_Minh',
    locale: 'en-VN',
    language: 'en' as const,
  };

  it('uses the device timezone and defaults a missing end to one hour', () => {
    const draft = service.fromExtraction(completeExtraction(), context);

    expect(draft).toMatchObject({
      title: 'Team planning',
      startDate: '2026-09-02',
      startTime: '09:30',
      endDate: '2026-09-02',
      endTime: '10:30',
      timeZone: 'Asia/Ho_Chi_Minh',
      reminderMinutesBeforeStart: null,
    });
    expect(draft.needsReviewFields).toEqual([]);
  });

  it('keeps source-language text and marks unsupported MVP concepts', () => {
    const draft = service.fromExtraction(
      completeExtraction({
        title: 'Họp nhóm sản phẩm',
        multipleEventsDetected: true,
        recurrenceDetected: true,
      }),
      context,
    );

    expect(draft.title).toBe('Họp nhóm sản phẩm');
    expect(draft.warnings).toEqual(
      expect.arrayContaining([
        'multiple_events',
        'recurrence_reduced_to_single',
      ]),
    );
  });

  it('returns an incomplete editable draft instead of inventing required data', () => {
    const draft = service.fromExtraction(
      completeExtraction({ title: null, startDate: null, startTime: null }),
      context,
    );

    expect(draft.title).toBeNull();
    expect(draft.startDate).toBeNull();
    expect(draft.startTime).toBeNull();
    expect(draft.needsReviewFields).toEqual(
      expect.arrayContaining(['title', 'startDate', 'startTime']),
    );
  });

  it('converts reviewed local values into UTC instants', () => {
    const values = service.validateReservation({
      title: 'Team planning',
      startDate: '2026-09-02',
      startTime: '09:30',
      endDate: '2026-09-02',
      endTime: '10:30',
      timeZone: 'Asia/Ho_Chi_Minh',
      location: null,
      notes: null,
      reminderMinutesBeforeStart: null,
    });

    expect(values.startAt.toISOString()).toBe('2026-09-02T02:30:00.000Z');
    expect(values.endAt.toISOString()).toBe('2026-09-02T03:30:00.000Z');
  });

  it('rejects an end that is not after the start', () => {
    expect(() =>
      service.validateReservation({
        title: 'Team planning',
        startDate: '2026-09-02',
        startTime: '10:30',
        endDate: '2026-09-02',
        endTime: '09:30',
        timeZone: 'Asia/Ho_Chi_Minh',
        location: null,
        notes: null,
        reminderMinutesBeforeStart: null,
      }),
    ).toThrow(AnalysisApiException);
  });
});
