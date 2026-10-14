import { HttpStatus } from '@nestjs/common';
import type {
  AnalysisRecord,
  AnalysisRepository,
  ItemRecord,
} from '../analysis/analysis.repository';
import { AnalysisKind, AnalysisStatus } from '../generated/prisma/client';
import { CalendarDraftService } from './calendar-draft.service';
import { CalendarHandler } from './calendar.handler';

const reservation = {
  title: 'Team planning',
  startDate: '2026-09-02',
  startTime: '09:30',
  endDate: '2026-09-02',
  endTime: '10:30',
  timeZone: 'Asia/Ho_Chi_Minh',
  location: 'Room 4',
  notes: null,
  reminderMinutesBeforeStart: 30,
};

const screenshot = {
  id: 'shot-1',
  userId: '7f1c2c1e-2f0b-4c59-9a55-0f6f5f3f6a01',
  sha256: 'abc',
  mimeType: 'image/jpeg',
  byteSize: 12,
  width: 1,
  height: 1,
  storageKey: 'shot.jpg',
  accessTokenHash: 'hash',
  createdAt: new Date('2026-09-02T00:00:00.000Z'),
  purgeAt: null,
};

function analysisRecord(
  overrides: Partial<AnalysisRecord> = {},
): AnalysisRecord {
  return {
    id: 'analysis-1',
    userId: '7f1c2c1e-2f0b-4c59-9a55-0f6f5f3f6a01',
    screenshotId: 'shot-1',
    idempotencyKey: '550e8400-e29b-41d4-a716-446655440000',
    kind: AnalysisKind.CALENDAR,
    status: AnalysisStatus.RESERVED,
    model: 'gemini-3.5-flash-lite',
    attemptCount: 1,
    draft: { ...reservation, needsReviewFields: [], warnings: [] },
    reservedDraft: reservation,
    detectedKinds: [AnalysisKind.CALENDAR],
    otherDrafts: {},
    switchLockedUntil: null,
    sample: false,
    createdAt: new Date('2026-09-02T00:00:00.000Z'),
    updatedAt: new Date('2026-09-02T00:00:00.000Z'),
    expiresAt: new Date(Date.now() + 60_000),
    screenshot,
    item: null,
    ...overrides,
  };
}

const androidIds = { androidCalendarId: 'cal-1', androidEventId: 'event-1' };

describe(CalendarHandler.name, () => {
  const repository = { reserve: jest.fn() };
  const handler = new CalendarHandler(
    repository as unknown as AnalysisRepository,
    new CalendarDraftService(),
  );

  beforeEach(() => {
    jest.resetAllMocks();
  });

  // The client sends only the two Android ids. Anything else in the body is
  // ignored, so a changed request cannot alter what was reserved.
  it('builds the payload from the reserved draft, not from the request body', () => {
    const built = handler.buildItem(analysisRecord(), {
      ...androidIds,
      title: 'Changed after the reservation',
      startAt: '2030-01-01T00:00:00.000Z',
    });

    expect(built).toEqual({
      externalId: 'event-1',
      payload: {
        title: 'Team planning',
        startAt: '2026-09-02T02:30:00.000Z',
        endAt: '2026-09-02T03:30:00.000Z',
        timeZone: 'Asia/Ho_Chi_Minh',
        location: 'Room 4',
        notes: null,
        reminderMinutesBeforeStart: 30,
        androidCalendarId: 'cal-1',
      },
    });
  });

  it('rejects finalize without Android ids', () => {
    expect.assertions(1);
    try {
      handler.buildItem(analysisRecord(), { androidCalendarId: 'cal-1' });
    } catch (error) {
      expect(error).toMatchObject({
        status: HttpStatus.BAD_REQUEST,
        response: { code: 'INVALID_ANDROID_EVENT' },
      });
    }
  });

  it('rejects finalize before a reservation', () => {
    expect.assertions(1);
    try {
      handler.buildItem(
        analysisRecord({ status: AnalysisStatus.DRAFT, reservedDraft: null }),
        androidIds,
      );
    } catch (error) {
      expect(error).toMatchObject({
        status: HttpStatus.CONFLICT,
        response: { code: 'DRAFT_NOT_RESERVED' },
      });
    }
  });

  it('returns the same item fields as v1, with the event id from externalId', () => {
    const built = handler.buildItem(analysisRecord(), androidIds);
    const stored = {
      payload: built.payload,
      externalId: built.externalId,
    } as unknown as ItemRecord;

    expect(handler.itemFields(stored)).toEqual({
      title: 'Team planning',
      startAt: '2026-09-02T02:30:00.000Z',
      endAt: '2026-09-02T03:30:00.000Z',
      timeZone: 'Asia/Ho_Chi_Minh',
      location: 'Room 4',
      notes: null,
      reminderMinutesBeforeStart: 30,
      androidCalendarId: 'cal-1',
      androidEventId: 'event-1',
    });
  });

  it('reserves the validated draft and answers with resolved instants', async () => {
    repository.reserve.mockResolvedValue(analysisRecord());

    await expect(
      handler.reserve(analysisRecord(), reservation),
    ).resolves.toEqual({
      analysisId: 'analysis-1',
      kind: 'calendar',
      status: 'reserved',
      draft: reservation,
      startAt: '2026-09-02T02:30:00.000Z',
      endAt: '2026-09-02T03:30:00.000Z',
    });
    expect(repository.reserve).toHaveBeenCalledWith('analysis-1', reservation);
  });
});
