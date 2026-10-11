import { HttpStatus } from '@nestjs/common';
import type {
  AnalysisRepository,
  ItemRecord,
} from '../analysis/analysis.repository';
import type { ScreenshotAccessService } from '../analysis/screenshot-access.service';
import { CalendarDraftService } from '../calendar/calendar-draft.service';
import { CalendarHandler } from '../calendar/calendar.handler';
import { AnalysisKind } from '../generated/prisma/client';
import { VocabularyDraftService } from '../vocabulary/vocabulary-draft.service';
import { VocabularyHandler } from '../vocabulary/vocabulary.handler';
import { ItemService } from './item.service';
import { KindRegistry } from './kind-registry';

const userId = '7f1c2c1e-2f0b-4c59-9a55-0f6f5f3f6a01';
const otherUserId = '7f1c2c1e-2f0b-4c59-9a55-0f6f5f3f6a02';

const screenshot = {
  id: 'shot-1',
  userId,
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

const event: ItemRecord = {
  id: 'item-1',
  userId,
  kind: AnalysisKind.CALENDAR,
  analysisId: 'analysis-1',
  screenshotId: 'shot-1',
  payload: {
    title: 'Team planning',
    startAt: '2026-09-02T02:30:00.000Z',
    endAt: '2026-09-02T03:30:00.000Z',
    timeZone: 'Asia/Ho_Chi_Minh',
    location: null,
    notes: null,
    reminderMinutesBeforeStart: 30,
    androidCalendarId: 'cal-1',
  },
  payloadVersion: 1,
  externalId: 'event-1',
  createdAt: new Date('2026-09-02T03:00:00.000Z'),
  screenshot,
};

const word: ItemRecord = {
  id: 'item-2',
  userId,
  kind: AnalysisKind.VOCABULARY,
  analysisId: 'analysis-2',
  screenshotId: 'shot-2',
  payload: {
    term: 'skepticism',
    definition: 'An attitude of doubting whether something is true.',
    partOfSpeech: 'noun',
    pronunciation: null,
    example: null,
    sourceSentence: 'The proposal was met with considerable skepticism.',
  },
  payloadVersion: 1,
  externalId: null,
  createdAt: new Date('2026-09-02T04:00:00.000Z'),
  screenshot: { ...screenshot, id: 'shot-2' },
};

describe(ItemService.name, () => {
  const repository = {
    listItems: jest.fn(),
    findItem: jest.fn(),
    deleteItem: jest.fn(),
  };
  const screenshots = { issue: jest.fn(), read: jest.fn() };

  const service = new ItemService(
    repository as unknown as AnalysisRepository,
    new KindRegistry([
      new CalendarHandler(
        repository as unknown as AnalysisRepository,
        new CalendarDraftService(),
      ),
      new VocabularyHandler(new VocabularyDraftService()),
    ]),
    screenshots as unknown as ScreenshotAccessService,
  );

  beforeEach(() => {
    jest.resetAllMocks();
  });

  // The exact bodies v1 returned from `/calendar-items` and
  // `/vocabulary-items`. The Android DTOs decode these keys.
  it('lists saved items of every kind without issuing screenshot tokens', async () => {
    repository.listItems.mockResolvedValue([word, event]);

    await expect(service.list(userId)).resolves.toEqual([
      {
        outcome: 'existing_item',
        kind: 'vocabulary',
        reused: true,
        item: {
          id: 'item-2',
          term: 'skepticism',
          definition: 'An attitude of doubting whether something is true.',
          partOfSpeech: 'noun',
          pronunciation: null,
          example: null,
          sourceSentence: 'The proposal was met with considerable skepticism.',
          createdAt: '2026-09-02T04:00:00.000Z',
          screenshot: undefined,
        },
      },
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
          reminderMinutesBeforeStart: 30,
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
    repository.findItem.mockResolvedValue(event);
    screenshots.issue.mockResolvedValue({
      url: '/api/items/item-1/screenshot',
      accessToken: 'fresh-token',
    });

    await expect(service.get(userId, 'item-1')).resolves.toMatchObject({
      kind: 'calendar',
      item: {
        id: 'item-1',
        screenshot: {
          url: '/api/items/item-1/screenshot',
          accessToken: 'fresh-token',
        },
      },
    });

    expect(screenshots.issue).toHaveBeenCalledWith(
      'shot-1',
      '/api/items/item-1/screenshot',
    );
  });

  it('reports a missing item as not found', async () => {
    repository.findItem.mockResolvedValue(null);

    await expect(service.get(userId, 'missing')).rejects.toMatchObject({
      status: HttpStatus.NOT_FOUND,
      response: { code: 'ITEM_NOT_FOUND' },
    });
    await expect(
      service.getScreenshot(userId, 'missing', 'token'),
    ).rejects.toMatchObject({ status: HttpStatus.NOT_FOUND });
  });

  // The repository filters by owner. These tests check that the service gives
  // it the user of the request.
  it("lists only the caller's items", async () => {
    repository.listItems.mockResolvedValue([]);

    await service.list(otherUserId);

    expect(repository.listItems).toHaveBeenCalledWith(otherUserId);
  });

  it('answers ITEM_NOT_FOUND for an item of another user', async () => {
    // What the repository answers for an id that belongs to someone else.
    repository.findItem.mockResolvedValue(null);

    await expect(service.get(otherUserId, 'item-1')).rejects.toMatchObject({
      status: HttpStatus.NOT_FOUND,
      response: { code: 'ITEM_NOT_FOUND' },
    });
    await expect(
      service.getScreenshot(otherUserId, 'item-1', 'a-valid-token'),
    ).rejects.toMatchObject({
      status: HttpStatus.NOT_FOUND,
      response: { code: 'ITEM_NOT_FOUND' },
    });

    expect(repository.findItem).toHaveBeenCalledWith(otherUserId, 'item-1');
    expect(screenshots.issue).not.toHaveBeenCalled();
    expect(screenshots.read).not.toHaveBeenCalled();
  });

  it('deletes an item only for its owner', async () => {
    repository.deleteItem.mockResolvedValue(null);

    await expect(service.delete(otherUserId, 'item-1')).resolves.toBeNull();

    expect(repository.deleteItem).toHaveBeenCalledWith(otherUserId, 'item-1');
  });

  // Leaving the row out would look like a deleted item, so the whole list fails.
  it('fails on a payload that does not match its kind', async () => {
    repository.listItems.mockResolvedValue([
      event,
      { ...word, payload: { term: 'skepticism' } },
    ]);

    await expect(service.list(userId)).rejects.toThrow();
  });

  it('fails on a calendar item that lost its Android event id', async () => {
    repository.listItems.mockResolvedValue([{ ...event, externalId: null }]);

    await expect(service.list(userId)).rejects.toThrow();
  });
});
