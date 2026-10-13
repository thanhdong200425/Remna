import { HttpStatus } from '@nestjs/common';
import type {
  AnalysisRepository,
  ItemRecord,
} from '../analysis/analysis.repository';
import type { ScreenshotAccessService } from '../analysis/screenshot-access.service';
import { CalendarDraftService } from '../calendar/calendar-draft.service';
import { CalendarHandler } from '../calendar/calendar.handler';
import { ContactDraftService } from '../contact/contact-draft.service';
import { ContactHandler } from '../contact/contact.handler';
import { AnalysisKind } from '../generated/prisma/client';
import { NoteDraftService } from '../note/note-draft.service';
import { NoteHandler } from '../note/note.handler';
import { PlaceDraftService } from '../place/place-draft.service';
import { PlaceHandler } from '../place/place.handler';
import { ReminderDraftService } from '../reminder/reminder-draft.service';
import { ReminderHandler } from '../reminder/reminder.handler';
import { TaskDraftService } from '../task/task-draft.service';
import { TaskHandler } from '../task/task.handler';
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

const place: ItemRecord = {
  ...word,
  id: 'item-3',
  kind: AnalysisKind.PLACE,
  analysisId: 'analysis-3',
  screenshotId: 'shot-3',
  payload: { name: 'Cafe Lumen', address: '12 Hang Bac, Hanoi', note: null },
  createdAt: new Date('2026-09-02T05:00:00.000Z'),
  screenshot: { ...screenshot, id: 'shot-3' },
};

// Invented values. The phone number is not real, and the domain is example.com.
const contact: ItemRecord = {
  ...word,
  id: 'item-4',
  kind: AnalysisKind.CONTACT,
  analysisId: 'analysis-4',
  screenshotId: 'shot-4',
  payload: {
    name: 'Anna Tran',
    company: 'Northwind Studio',
    jobTitle: null,
    phones: ['+84 90 555 0101'],
    emails: ['anna@example.com'],
  },
  createdAt: new Date('2026-09-02T06:00:00.000Z'),
  screenshot: { ...screenshot, id: 'shot-4' },
};

const task: ItemRecord = {
  ...word,
  id: 'item-5',
  kind: AnalysisKind.TASK,
  analysisId: 'analysis-5',
  screenshotId: 'shot-5',
  payload: {
    title: 'Send the report',
    dueDate: '2026-10-16',
    dueTime: null,
    timeZone: 'Asia/Ho_Chi_Minh',
    note: null,
  },
  createdAt: new Date('2026-09-02T07:00:00.000Z'),
  screenshot: { ...screenshot, id: 'shot-5' },
};

const reminder: ItemRecord = {
  ...word,
  id: 'item-6',
  kind: AnalysisKind.REMINDER,
  analysisId: 'analysis-6',
  screenshotId: 'shot-6',
  payload: {
    title: 'Call mom',
    date: '2026-10-12',
    time: '18:00',
    timeZone: 'Asia/Ho_Chi_Minh',
    note: null,
  },
  createdAt: new Date('2026-09-02T08:00:00.000Z'),
  screenshot: { ...screenshot, id: 'shot-6' },
};

const note: ItemRecord = {
  ...word,
  id: 'item-7',
  kind: AnalysisKind.NOTE,
  analysisId: 'analysis-7',
  screenshotId: 'shot-7',
  payload: {
    title: 'Overnight oats',
    text: '½ cup oats\n½ cup milk',
    links: ['https://example.com/overnight-oats'],
  },
  createdAt: new Date('2026-09-02T09:00:00.000Z'),
  screenshot: { ...screenshot, id: 'shot-7' },
};

describe(ItemService.name, () => {
  const repository = {
    listItems: jest.fn(),
    findItem: jest.fn(),
    deleteItem: jest.fn(),
    linkExternalId: jest.fn(),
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
      new PlaceHandler(new PlaceDraftService()),
      new ContactHandler(new ContactDraftService()),
      new TaskHandler(new TaskDraftService()),
      new ReminderHandler(new ReminderDraftService()),
      new NoteHandler(new NoteDraftService()),
    ]),
    screenshots as unknown as ScreenshotAccessService,
  );

  beforeEach(() => {
    jest.resetAllMocks();
  });

  // The Android DTOs of a place and of a contact decode these keys.
  it('lists a saved place and a saved contact with their own fields', async () => {
    repository.listItems.mockResolvedValue([contact, place]);

    await expect(service.list(userId)).resolves.toEqual([
      {
        outcome: 'existing_item',
        kind: 'contact',
        reused: true,
        item: {
          id: 'item-4',
          name: 'Anna Tran',
          company: 'Northwind Studio',
          jobTitle: null,
          phones: ['+84 90 555 0101'],
          emails: ['anna@example.com'],
          createdAt: '2026-09-02T06:00:00.000Z',
          screenshot: undefined,
        },
      },
      {
        outcome: 'existing_item',
        kind: 'place',
        reused: true,
        item: {
          id: 'item-3',
          name: 'Cafe Lumen',
          address: '12 Hang Bac, Hanoi',
          note: null,
          createdAt: '2026-09-02T05:00:00.000Z',
          screenshot: undefined,
        },
      },
    ]);
  });

  // The Android DTO of a note decodes these keys.
  it('lists a saved note with its title, its text and its links', async () => {
    repository.listItems.mockResolvedValue([note]);

    await expect(service.list(userId)).resolves.toEqual([
      {
        outcome: 'existing_item',
        kind: 'note',
        reused: true,
        item: {
          id: 'item-7',
          title: 'Overnight oats',
          text: '½ cup oats\n½ cup milk',
          links: ['https://example.com/overnight-oats'],
          createdAt: '2026-09-02T09:00:00.000Z',
          screenshot: undefined,
        },
      },
    ]);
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
          ankiNoteId: null,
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

  describe('linkAnkiNote', () => {
    const noteId = '1728610000000';

    it('links an Anki note to a word of the caller', async () => {
      repository.findItem.mockResolvedValue(word);
      repository.linkExternalId.mockResolvedValue('linked');

      await expect(
        service.linkAnkiNote(userId, 'item-2', { noteId }),
      ).resolves.toBeUndefined();

      expect(repository.findItem).toHaveBeenCalledWith(userId, 'item-2');
      expect(repository.linkExternalId).toHaveBeenCalledWith({
        userId,
        id: 'item-2',
        kind: AnalysisKind.VOCABULARY,
        externalId: noteId,
      });
      // An item answer would end the screenshot token the open screen uses.
      expect(screenshots.issue).not.toHaveBeenCalled();
    });

    it('shows the linked note in the item answer', async () => {
      repository.listItems.mockResolvedValue([{ ...word, externalId: noteId }]);

      await expect(service.list(userId)).resolves.toMatchObject([
        { kind: 'vocabulary', item: { id: 'item-2', ankiNoteId: noteId } },
      ]);
    });

    // The app sends the link again after a lost answer.
    it('writes nothing for the note the word has already', async () => {
      repository.findItem.mockResolvedValue({ ...word, externalId: noteId });

      await expect(
        service.linkAnkiNote(userId, 'item-2', { noteId }),
      ).resolves.toBeUndefined();

      expect(repository.linkExternalId).not.toHaveBeenCalled();
    });

    // The user deleted the note in Anki and sent the word again.
    it('replaces an old note id with a new one', async () => {
      repository.findItem.mockResolvedValue({ ...word, externalId: '111' });
      repository.linkExternalId.mockResolvedValue('linked');

      await service.linkAnkiNote(userId, 'item-2', { noteId });

      expect(repository.linkExternalId).toHaveBeenCalledWith(
        expect.objectContaining({ externalId: noteId }),
      );
    });

    it.each([
      ['no body', undefined],
      ['no note id', {}],
      ['a number', { noteId: 1728610000000 }],
      ['text', { noteId: 'abc' }],
      ['zero', { noteId: '0' }],
      ['a negative number', { noteId: '-5' }],
      ['more digits than a 64-bit number', { noteId: '12345678901234567890' }],
    ])('rejects %s as a note id', async (_name, body) => {
      await expect(
        service.linkAnkiNote(userId, 'item-2', body),
      ).rejects.toMatchObject({
        status: HttpStatus.BAD_REQUEST,
        response: { code: 'INVALID_ANKI_NOTE' },
      });

      expect(repository.findItem).not.toHaveBeenCalled();
    });

    it('answers ITEM_NOT_FOUND when linking an item of another user', async () => {
      repository.findItem.mockResolvedValue(null);

      await expect(
        service.linkAnkiNote(otherUserId, 'item-2', { noteId }),
      ).rejects.toMatchObject({
        status: HttpStatus.NOT_FOUND,
        response: { code: 'ITEM_NOT_FOUND' },
      });

      expect(repository.linkExternalId).not.toHaveBeenCalled();
    });

    // The item was deleted between the read and the write.
    it('answers ITEM_NOT_FOUND when the write matches no row', async () => {
      repository.findItem.mockResolvedValue(word);
      repository.linkExternalId.mockResolvedValue('missing');

      await expect(
        service.linkAnkiNote(userId, 'item-2', { noteId }),
      ).rejects.toMatchObject({ response: { code: 'ITEM_NOT_FOUND' } });
    });

    // Its `externalId` is the Android event id. This route must never change it.
    it('refuses to link an Anki note to a calendar item', async () => {
      repository.findItem.mockResolvedValue(event);

      await expect(
        service.linkAnkiNote(userId, 'item-1', { noteId }),
      ).rejects.toMatchObject({
        status: HttpStatus.CONFLICT,
        response: { code: 'ANKI_LINK_NOT_SUPPORTED' },
      });

      expect(repository.linkExternalId).not.toHaveBeenCalled();
    });

    it('refuses to link an Anki note to a place, a contact or a note', async () => {
      for (const item of [place, contact, note]) {
        repository.findItem.mockResolvedValue(item);

        await expect(
          service.linkAnkiNote(userId, item.id, { noteId }),
        ).rejects.toMatchObject({
          status: HttpStatus.CONFLICT,
          response: { code: 'ANKI_LINK_NOT_SUPPORTED' },
        });
      }

      expect(repository.linkExternalId).not.toHaveBeenCalled();
    });

    it('answers ANKI_NOTE_ALREADY_LINKED when another word has the note', async () => {
      repository.findItem.mockResolvedValue(word);
      repository.linkExternalId.mockResolvedValue('taken');

      await expect(
        service.linkAnkiNote(userId, 'item-2', { noteId }),
      ).rejects.toMatchObject({
        status: HttpStatus.CONFLICT,
        response: {
          code: 'ANKI_NOTE_ALREADY_LINKED',
          message: 'Anki already has this word from another saved word.',
        },
      });
    });
  });

  describe('linkCalendarEvent', () => {
    const eventId = '4021';

    it('links a calendar event to a task or a reminder of the caller', async () => {
      for (const item of [task, reminder]) {
        repository.findItem.mockResolvedValue(item);
        repository.linkExternalId.mockResolvedValue('linked');

        await expect(
          service.linkCalendarEvent(userId, item.id, { eventId }),
        ).resolves.toBeUndefined();

        expect(repository.linkExternalId).toHaveBeenLastCalledWith({
          userId,
          id: item.id,
          kind: item.kind,
          externalId: eventId,
        });
      }
      expect(screenshots.issue).not.toHaveBeenCalled();
    });

    // The Android DTOs of a task and of a reminder decode these keys.
    it('lists a task and a reminder with their fields and the event id', async () => {
      repository.listItems.mockResolvedValue([
        reminder,
        { ...task, externalId: eventId },
      ]);

      await expect(service.list(userId)).resolves.toEqual([
        {
          outcome: 'existing_item',
          kind: 'reminder',
          reused: true,
          item: {
            id: 'item-6',
            title: 'Call mom',
            date: '2026-10-12',
            time: '18:00',
            timeZone: 'Asia/Ho_Chi_Minh',
            note: null,
            calendarEventId: null,
            createdAt: '2026-09-02T08:00:00.000Z',
            screenshot: undefined,
          },
        },
        {
          outcome: 'existing_item',
          kind: 'task',
          reused: true,
          item: {
            id: 'item-5',
            title: 'Send the report',
            dueDate: '2026-10-16',
            dueTime: null,
            timeZone: 'Asia/Ho_Chi_Minh',
            note: null,
            calendarEventId: eventId,
            createdAt: '2026-09-02T07:00:00.000Z',
            screenshot: undefined,
          },
        },
      ]);
    });

    it('writes nothing for the event the item has already', async () => {
      repository.findItem.mockResolvedValue({ ...task, externalId: eventId });

      await service.linkCalendarEvent(userId, 'item-5', { eventId });

      expect(repository.linkExternalId).not.toHaveBeenCalled();
    });

    it.each([
      ['no body', undefined],
      ['a number', { eventId: 4021 }],
      ['text', { eventId: 'abc' }],
      ['zero', { eventId: '0' }],
    ])('rejects %s as an event id', async (_name, body) => {
      await expect(
        service.linkCalendarEvent(userId, 'item-5', body),
      ).rejects.toMatchObject({
        status: HttpStatus.BAD_REQUEST,
        response: { code: 'INVALID_CALENDAR_EVENT' },
      });

      expect(repository.findItem).not.toHaveBeenCalled();
    });

    // A saved event has its own Android event id, set at finalize.
    it('refuses every other kind', async () => {
      for (const item of [event, word, place, contact, note]) {
        repository.findItem.mockResolvedValue(item);

        await expect(
          service.linkCalendarEvent(userId, item.id, { eventId }),
        ).rejects.toMatchObject({
          status: HttpStatus.CONFLICT,
          response: { code: 'CALENDAR_LINK_NOT_SUPPORTED' },
        });
      }

      expect(repository.linkExternalId).not.toHaveBeenCalled();
    });

    it('answers ITEM_NOT_FOUND for an item of another user', async () => {
      repository.findItem.mockResolvedValue(null);

      await expect(
        service.linkCalendarEvent(otherUserId, 'item-5', { eventId }),
      ).rejects.toMatchObject({ response: { code: 'ITEM_NOT_FOUND' } });
    });

    it('answers CALENDAR_EVENT_ALREADY_LINKED when another item has the event', async () => {
      repository.findItem.mockResolvedValue(task);
      repository.linkExternalId.mockResolvedValue('taken');

      await expect(
        service.linkCalendarEvent(userId, 'item-5', { eventId }),
      ).rejects.toMatchObject({
        status: HttpStatus.CONFLICT,
        response: { code: 'CALENDAR_EVENT_ALREADY_LINKED' },
      });
    });
  });
});
