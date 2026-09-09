import type {
  AnalysisRepository,
  CalendarItemRecord,
} from '../analysis/analysis.repository';
import type { ScreenshotAccessService } from '../analysis/screenshot-access.service';
import { CalendarDraftService } from './calendar-draft.service';
import { CalendarItemService } from './calendar-item.service';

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

describe(CalendarItemService.name, () => {
  const repository = {
    listCalendarItems: jest.fn(),
    findCalendarItem: jest.fn(),
  };
  const screenshots = { issue: jest.fn(), read: jest.fn() };

  const service = new CalendarItemService(
    repository as unknown as AnalysisRepository,
    new CalendarDraftService(),
    screenshots as unknown as ScreenshotAccessService,
  );

  beforeEach(() => {
    jest.resetAllMocks();
    screenshots.issue.mockResolvedValue({
      url: '/api/calendar-items/item-1/screenshot',
      accessToken: 'token',
    });
  });

  it('lists saved items without issuing screenshot tokens', async () => {
    repository.listCalendarItems.mockResolvedValue([item]);

    await expect(service.listItems()).resolves.toEqual([
      {
        outcome: 'existing_item',
        kind: 'calendar',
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

    expect(screenshots.issue).not.toHaveBeenCalled();
  });

  it('issues a screenshot token only when loading one item', async () => {
    repository.findCalendarItem.mockResolvedValue(item);

    await expect(service.getItem('item-1')).resolves.toMatchObject({
      item: {
        id: 'item-1',
        screenshot: {
          url: '/api/calendar-items/item-1/screenshot',
          accessToken: 'token',
        },
      },
    });

    expect(screenshots.issue).toHaveBeenCalledWith(
      'shot-1',
      '/api/calendar-items/item-1/screenshot',
    );
  });

  it('reports a missing item as not found', async () => {
    repository.findCalendarItem.mockResolvedValue(null);

    await expect(service.getItem('missing')).rejects.toMatchObject({
      response: { code: 'CALENDAR_ITEM_NOT_FOUND' },
    });
  });
});
