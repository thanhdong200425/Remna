import { HttpStatus } from '@nestjs/common';
import { CalendarAnalysisStatus } from '../generated/prisma/client';
import { CalendarAnalysisService } from './calendar-analysis.service';
import type { LangChainCalendarAgent } from './calendar-agent.service';
import { CalendarApiException } from './calendar-api.exception';
import { CalendarDraftService } from './calendar-draft.service';
import type {
  AnalysisRecord,
  CalendarItemRecord,
  CalendarRepository,
} from './calendar.repository';
import type { ImageStorageService } from './image-storage.service';

const validDraft = {
  title: 'Team planning',
  startDate: '2026-09-02',
  startTime: '09:30',
  endDate: '2026-09-02',
  endTime: '10:30',
  timeZone: 'Asia/Ho_Chi_Minh',
  location: null,
  notes: null,
  reminderMinutesBeforeStart: null,
  needsReviewFields: [],
  warnings: [],
};

const reservation = {
  title: 'Team planning',
  startDate: '2026-09-02',
  startTime: '09:30',
  endDate: '2026-09-02',
  endTime: '10:30',
  timeZone: 'Asia/Ho_Chi_Minh',
  location: null,
  notes: null,
  reminderMinutesBeforeStart: null,
};

const analysisContext = {
  now: '2026-09-01T12:00:00+07:00',
  timeZone: 'Asia/Ho_Chi_Minh',
  locale: 'en-VN',
};

const screenshot = {
  id: 'shot-1',
  sha256: 'abc',
  mimeType: 'image/jpeg',
  byteSize: 12,
  width: 1,
  height: 1,
  storageKey: 'shot.jpg',
  accessTokenHash: 'hash',
  createdAt: new Date('2026-09-02T00:00:00.000Z'),
  purgeAt: null,
  analysis: null,
  calendarItem: null,
};

const item: CalendarItemRecord = {
  id: 'item-1',
  analysisId: 'analysis-1',
  screenshotId: 'shot-1',
  title: 'Team planning',
  startAt: new Date('2026-09-02T02:30:00.000Z'),
  endAt: new Date('2026-09-02T03:30:00.000Z'),
  timeZone: 'Asia/Ho_Chi_Minh',
  androidCalendarId: 'cal-1',
  androidEventId: 'event-1',
  optionalFields: {
    location: null,
    notes: null,
    reminderMinutesBeforeStart: null,
  },
  createdAt: new Date('2026-09-02T03:00:00.000Z'),
  screenshot,
};

function analysisRecord(
  overrides: Partial<AnalysisRecord> = {},
): AnalysisRecord {
  return {
    id: 'analysis-1',
    screenshotId: 'shot-1',
    idempotencyKey: '550e8400-e29b-41d4-a716-446655440000',
    status: CalendarAnalysisStatus.DRAFT,
    model: 'gemini-3.5-flash-lite',
    attemptCount: 1,
    draft: validDraft,
    reservedDraft: null,
    createdAt: new Date('2026-09-02T00:00:00.000Z'),
    updatedAt: new Date('2026-09-02T00:00:00.000Z'),
    expiresAt: new Date(Date.now() + 60_000),
    screenshot,
    calendarItem: null,
    ...overrides,
  };
}

describe(CalendarAnalysisService.name, () => {
  const repository = {
    findDuplicate: jest.fn(),
    findAnalysis: jest.fn(),
    createAnalysis: jest.fn(),
    reserve: jest.fn(),
    finalize: jest.fn(),
    listItems: jest.fn(),
    findItem: jest.fn(),
    replaceScreenshotToken: jest.fn(),
    deleteDraft: jest.fn(),
    deleteItem: jest.fn(),
    expiredDrafts: jest.fn(),
  };
  const storage = {
    save: jest.fn(),
    issueAccessToken: jest.fn(),
    read: jest.fn(),
    delete: jest.fn(),
    tokenMatches: jest.fn(),
  };
  const imageValidator = {
    validate: jest.fn(),
  };
  const agent = {
    analyze: jest.fn(),
  };

  const service = new CalendarAnalysisService(
    repository as unknown as CalendarRepository,
    storage as unknown as ImageStorageService,
    imageValidator,
    new CalendarDraftService(),
    agent as unknown as LangChainCalendarAgent,
  );

  beforeEach(() => {
    jest.resetAllMocks();
    imageValidator.validate.mockResolvedValue({
      bytes: Buffer.from('img'),
      mimeType: 'image/jpeg',
      byteSize: 3,
      width: 1,
      height: 1,
      sha256: 'abc',
    });
    storage.issueAccessToken.mockReturnValue({
      accessToken: 'token',
      accessTokenHash: 'token-hash',
    });
  });

  it('reuses a live analysis for the same screenshot bytes', async () => {
    repository.findDuplicate.mockResolvedValue(analysisRecord());

    await expect(
      service.analyze({
        file: { buffer: Buffer.from('img'), mimetype: 'image/jpeg' },
        idempotencyKey: '550e8400-e29b-41d4-a716-446655440001',
        context: analysisContext,
      }),
    ).resolves.toMatchObject({
      outcome: 'draft',
      reused: true,
      analysisId: 'analysis-1',
    });

    expect(agent.analyze).not.toHaveBeenCalled();
  });

  it('deletes an expired unconfirmed duplicate so the same image can be analyzed again', async () => {
    repository.findDuplicate.mockResolvedValue(
      analysisRecord({ expiresAt: new Date(Date.now() - 1_000) }),
    );
    repository.deleteDraft.mockResolvedValue('shot.jpg');
    storage.save.mockResolvedValue({
      storageKey: 'new.jpg',
      accessToken: 'token',
      accessTokenHash: 'hash',
    });
    agent.analyze.mockResolvedValue({
      extraction: {
        kind: 'calendar',
        unsupportedReason: null,
        unsupportedMessage: null,
        title: 'Team planning',
        startDate: '2026-09-02',
        startTime: '09:30',
        endDate: '2026-09-02',
        endTime: '10:30',
        durationMinutes: null,
        timeZone: null,
        location: null,
        notes: null,
        reminderMinutesBeforeStart: null,
        needsReviewFields: [],
        multipleEventsDetected: false,
        allDayDetected: false,
        recurrenceDetected: false,
      },
      attemptCount: 1,
    });
    repository.createAnalysis.mockResolvedValue(analysisRecord());

    await service.analyze({
      file: { buffer: Buffer.from('img'), mimetype: 'image/jpeg' },
      idempotencyKey: '550e8400-e29b-41d4-a716-446655440001',
      context: analysisContext,
    });

    expect(repository.deleteDraft).toHaveBeenCalledWith('analysis-1');
    expect(agent.analyze).toHaveBeenCalled();
  });

  it('rejects reserve and finalize after the draft expires', async () => {
    repository.findAnalysis.mockResolvedValue(
      analysisRecord({ expiresAt: new Date(Date.now() - 1_000) }),
    );

    await expect(
      service.reserve('analysis-1', reservation),
    ).rejects.toMatchObject({
      status: HttpStatus.NOT_FOUND,
    });
    await expect(
      service.finalize('analysis-1', {
        androidCalendarId: 'cal-1',
        androidEventId: 'event-1',
      }),
    ).rejects.toBeInstanceOf(CalendarApiException);
    expect(repository.reserve).not.toHaveBeenCalled();
    expect(repository.finalize).not.toHaveBeenCalled();
  });

  it('lists saved items without rotating screenshot tokens', async () => {
    repository.listItems.mockResolvedValue([item]);

    const listed = await service.listItems();
    expect(listed).toEqual([
      {
        outcome: 'existing_item',
        reused: true,
        item: {
          id: 'item-1',
          title: 'Team planning',
          startAt: '2026-09-02T02:30:00.000Z',
          endAt: '2026-09-02T03:30:00.000Z',
          timeZone: 'Asia/Ho_Chi_Minh',
          location: null,
          notes: null,
          reminderMinutesBeforeStart: null,
          androidCalendarId: 'cal-1',
          androidEventId: 'event-1',
          createdAt: '2026-09-02T03:00:00.000Z',
          screenshot: undefined,
        },
      },
    ]);

    expect(storage.issueAccessToken).not.toHaveBeenCalled();
    expect(repository.replaceScreenshotToken).not.toHaveBeenCalled();
  });

  it('issues a screenshot token only when loading one item', async () => {
    repository.findItem.mockResolvedValue(item);

    await expect(service.getItem('item-1')).resolves.toMatchObject({
      item: {
        id: 'item-1',
        screenshot: {
          url: '/api/calendar-items/item-1/screenshot',
          accessToken: 'token',
        },
      },
    });

    expect(repository.replaceScreenshotToken).toHaveBeenCalledWith(
      'shot-1',
      'token-hash',
    );
  });
});
