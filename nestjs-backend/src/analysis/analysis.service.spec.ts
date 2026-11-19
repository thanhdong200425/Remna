import { HttpStatus } from '@nestjs/common';
import { CalendarDraftService } from '../calendar/calendar-draft.service';
import { CalendarHandler } from '../calendar/calendar.handler';
import { ContactDraftService } from '../contact/contact-draft.service';
import { ContactHandler } from '../contact/contact.handler';
import { AnalysisKind, AnalysisStatus } from '../generated/prisma/client';
import type { ItemService } from '../items/item.service';
import { KindRegistry } from '../items/kind-registry';
import { PlaceDraftService } from '../place/place-draft.service';
import { PlaceHandler } from '../place/place.handler';
import type { ScanUsageService } from '../usage/scan-usage.service';
import { VocabularyDraftService } from '../vocabulary/vocabulary-draft.service';
import { VocabularyHandler } from '../vocabulary/vocabulary.handler';
import type { VocabularySelectionService } from '../vocabulary/vocabulary-selection.service';
import { AnalysisApiException } from './analysis-api.exception';
import {
  type ExtractionValidator,
  InvalidAgentOutputError,
  type LangChainAnalysisAgent,
} from './analysis-agent.service';
import type { AgentExtraction } from './analysis.schemas';
import type {
  AnalysisRecord,
  AnalysisRepository,
  ItemRecord,
} from './analysis.repository';
import { AnalysisService } from './analysis.service';
import type { ImageStorageService } from './image-storage.service';
import { KindSwitchService } from './kind-switch.service';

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
  language: 'en' as const,
};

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

const item: ItemRecord = {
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
    reminderMinutesBeforeStart: null,
    androidCalendarId: 'cal-1',
  },
  payloadVersion: 1,
  externalId: 'event-1',
  createdAt: new Date('2026-09-02T03:00:00.000Z'),
  screenshot,
};

const vocabularyDraft = {
  sourceSentence: 'The proposal was met with considerable skepticism.',
  candidates: [
    {
      term: 'skepticism',
      surfaceForm: 'skepticism',
      definition: 'An attitude of doubting whether something is true.',
      partOfSpeech: 'noun',
      pronunciation: null,
      example: null,
      origin: 'detected',
    },
  ],
  selectedTerm: null,
};

const calendarExtraction = {
  kind: 'calendar',
  alternativeKinds: [],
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
  sourceSentence: null,
  candidates: [],
  places: [],
  contacts: [],
  tasks: [],
  reminders: [],
  noteTitle: null,
  noteText: null,
  noteLinks: [],
};

const vocabularyExtraction = {
  ...calendarExtraction,
  kind: 'vocabulary',
  title: null,
  startDate: null,
  startTime: null,
  endDate: null,
  endTime: null,
  sourceSentence: 'The proposal was met with considerable skepticism.',
  candidates: [
    {
      term: 'proposal',
      surfaceForm: 'proposal',
      definition: 'A plan put forward for consideration.',
      partOfSpeech: 'noun',
      pronunciation: null,
      example: null,
    },
    {
      term: 'skepticism',
      surfaceForm: 'skepticism',
      definition: 'An attitude of doubting whether something is true.',
      partOfSpeech: 'noun',
      pronunciation: '/ˈskɛp.tɪ.sɪ.zəm/',
      example: null,
    },
  ],
};

const emptyExtraction = {
  ...calendarExtraction,
  title: null,
  startDate: null,
  startTime: null,
  endDate: null,
  endTime: null,
};

// Invented values. The phone number is not real, and the domain is example.com.
const lumen = {
  name: 'Cafe Lumen',
  address: '12 Hang Bac, Hanoi',
  note: 'Egg coffee',
};
const giang = { name: 'Giang Cafe', address: null, note: null };
const placeExtraction = {
  ...emptyExtraction,
  kind: 'place',
  places: [lumen, giang],
};

const anna = {
  name: 'Anna Tran',
  company: 'Northwind Studio',
  jobTitle: 'Product designer',
  phones: ['+84 90 555 0101'],
  emails: ['anna@example.com'],
};
const contactExtraction = {
  ...emptyExtraction,
  kind: 'contact',
  contacts: [anna],
};

function analysisRecord(
  overrides: Partial<AnalysisRecord> = {},
): AnalysisRecord {
  return {
    id: 'analysis-1',
    userId,
    screenshotId: 'shot-1',
    idempotencyKey: '550e8400-e29b-41d4-a716-446655440000',
    kind: AnalysisKind.CALENDAR,
    status: AnalysisStatus.DRAFT,
    model: 'gemini-3.5-flash-lite',
    attemptCount: 1,
    draft: validDraft,
    reservedDraft: null,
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

describe(AnalysisService.name, () => {
  const repository = {
    findDuplicate: jest.fn(),
    findAnalysis: jest.fn(),
    createAnalysis: jest.fn(),
    updateDraft: jest.fn(),
    reserve: jest.fn(),
    switchKind: jest.fn(),
    rememberMissingKind: jest.fn(),
    lockKindSwitch: jest.fn(),
    unlockKindSwitch: jest.fn(),
    finalizeItem: jest.fn(),
    deleteDraft: jest.fn(),
    expiredDrafts: jest.fn(),
  };
  const storage = { save: jest.fn(), read: jest.fn(), delete: jest.fn() };
  const imageValidator = { validate: jest.fn() };
  const items = { envelopeWithFreshToken: jest.fn() };
  const vocabularySelection = { selectTerm: jest.fn() };
  const usage = { reserve: jest.fn(), release: jest.fn() };
  const ticket = {
    type: 'weekly',
    userId,
    weekStart: new Date('2026-10-12T00:00:00.000Z'),
  };
  const agent = {
    model: 'gemini-test-model',
    analyze: jest.fn(),
    analyzeAs: jest.fn(),
    defineTerm: jest.fn(),
  };

  // The handlers are real, so these tests also cover the wiring between the
  // service, the registry, and each kind.
  const calendar = new CalendarHandler(
    repository as unknown as AnalysisRepository,
    new CalendarDraftService(),
  );
  const kinds = new KindRegistry([
    calendar,
    new VocabularyHandler(new VocabularyDraftService()),
    new PlaceHandler(new PlaceDraftService()),
    new ContactHandler(new ContactDraftService()),
  ]);
  const service = new AnalysisService(
    repository as unknown as AnalysisRepository,
    storage as unknown as ImageStorageService,
    imageValidator,
    kinds,
    items as unknown as ItemService,
    calendar,
    vocabularySelection as unknown as VocabularySelectionService,
    new KindSwitchService(
      repository as unknown as AnalysisRepository,
      storage as unknown as ImageStorageService,
      kinds,
      usage as unknown as ScanUsageService,
      agent as unknown as LangChainAnalysisAgent,
    ),
    usage as unknown as ScanUsageService,
    agent as unknown as LangChainAnalysisAgent,
  );

  function switchTo(kind: unknown): Promise<unknown> {
    return service.switchKind(userId, 'analysis-1', {
      kind,
      context: analysisContext,
    });
  }

  function analyze(): Promise<unknown> {
    return service.analyze({
      userId,
      file: { buffer: Buffer.from('img'), mimetype: 'image/jpeg' },
      idempotencyKey: '550e8400-e29b-41d4-a716-446655440001',
      context: analysisContext,
    });
  }

  beforeEach(() => {
    jest.resetAllMocks();
    // The user has scans left. `scan-usage.service.spec.ts` tests the limit.
    usage.reserve.mockResolvedValue(ticket);
    // The switch lock is free. `kind-switch.service.spec.ts` tests a held lock.
    repository.lockKindSwitch.mockResolvedValue(new Date(Date.now() + 180_000));
    imageValidator.validate.mockResolvedValue({
      bytes: Buffer.from('img'),
      mimeType: 'image/jpeg',
      byteSize: 3,
      width: 1,
      height: 1,
      sha256: 'abc',
    });
    storage.save.mockResolvedValue({
      storageKey: 'new.jpg',
      accessToken: 'token',
      accessTokenHash: 'hash',
    });
    items.envelopeWithFreshToken.mockResolvedValue({
      outcome: 'existing_item',
      kind: 'calendar',
    });
  });

  it('reuses a live analysis for the same screenshot bytes', async () => {
    repository.findDuplicate.mockResolvedValue(analysisRecord());

    await expect(analyze()).resolves.toMatchObject({
      outcome: 'draft',
      kind: 'calendar',
      reused: true,
      analysisId: 'analysis-1',
    });

    expect(agent.analyze).not.toHaveBeenCalled();
    // The app repeats a request whose answer it never received.
    expect(usage.reserve).not.toHaveBeenCalled();
  });

  it('takes one scan for a new screenshot, and keeps it when there is a result', async () => {
    agent.analyze.mockResolvedValue({
      extraction: calendarExtraction,
      model: 'gemini-test-model',
      attemptCount: 1,
    });
    repository.createAnalysis.mockResolvedValue(analysisRecord());

    await analyze();

    expect(usage.reserve).toHaveBeenCalledTimes(1);
    expect(usage.reserve).toHaveBeenCalledWith(userId, { sample: false });
    expect(usage.release).not.toHaveBeenCalled();
    expect(repository.createAnalysis).toHaveBeenCalledWith(
      expect.objectContaining({ sample: false }),
    );
  });

  it.each(['SCAN_LIMIT_REACHED', 'SAMPLE_LIMIT_REACHED'])(
    'stores nothing and calls no agent for %s',
    async (code) => {
      const limit = new AnalysisApiException(
        HttpStatus.TOO_MANY_REQUESTS,
        code,
        'You used all your scans for this week.',
      );
      usage.reserve.mockRejectedValue(limit);

      await expect(analyze()).rejects.toBe(limit);

      expect(storage.save).not.toHaveBeenCalled();
      expect(agent.analyze).not.toHaveBeenCalled();
      expect(usage.release).not.toHaveBeenCalled();
    },
  );

  it('marks the analysis of a free onboarding sample', async () => {
    usage.reserve.mockResolvedValue({ type: 'sample', userId });
    agent.analyze.mockResolvedValue({
      extraction: calendarExtraction,
      model: 'gemini-test-model',
      attemptCount: 1,
    });
    repository.createAnalysis.mockResolvedValue(analysisRecord());

    await service.analyze({
      userId,
      file: { buffer: Buffer.from('img'), mimetype: 'image/jpeg' },
      idempotencyKey: '550e8400-e29b-41d4-a716-446655440001',
      context: { ...analysisContext, sample: true },
    });

    expect(usage.reserve).toHaveBeenCalledWith(userId, { sample: true });
    expect(repository.createAnalysis).toHaveBeenCalledWith(
      expect.objectContaining({ sample: true }),
    );
  });

  it('gives the scan and the AI call back when the agent does not answer', async () => {
    agent.analyze.mockRejectedValue(new Error('provider down'));

    await expect(analyze()).rejects.toMatchObject({
      response: { code: 'ANALYSIS_UNAVAILABLE' },
    });

    expect(usage.release).toHaveBeenCalledWith(ticket, 'server_error');
  });

  it('gives the scan back when another request stored the same screenshot first', async () => {
    agent.analyze.mockResolvedValue({
      extraction: calendarExtraction,
      model: 'gemini-test-model',
      attemptCount: 1,
    });
    repository.findDuplicate
      .mockResolvedValueOnce(null)
      .mockResolvedValueOnce(analysisRecord());
    repository.createAnalysis.mockRejectedValue(new Error('unique'));

    await expect(analyze()).resolves.toMatchObject({ reused: true });

    expect(usage.release).toHaveBeenCalledWith(ticket, 'no_result');
  });

  // The repository filters by owner. These tests check that the service gives
  // it the user of the request and never a row's own user.
  it("looks for a duplicate only among the caller's analyses", async () => {
    repository.findDuplicate.mockResolvedValue(analysisRecord());

    await analyze();

    expect(repository.findDuplicate).toHaveBeenCalledWith(
      userId,
      '550e8400-e29b-41d4-a716-446655440001',
      'abc',
    );
  });

  it('stores a new analysis for the caller', async () => {
    agent.analyze.mockResolvedValue({
      extraction: calendarExtraction,
      model: 'gemini-test-model',
      attemptCount: 1,
    });
    repository.createAnalysis.mockResolvedValue(analysisRecord());

    await analyze();

    expect(repository.createAnalysis).toHaveBeenCalledWith(
      expect.objectContaining({ userId }),
    );
  });

  // The model id is a setting now, so the row must say which model answered.
  it('stores the fallback model from the result and reserves only one scan', async () => {
    agent.analyze.mockResolvedValue({
      extraction: calendarExtraction,
      model: 'claude-haiku-5-5',
      attemptCount: 2,
    });
    repository.createAnalysis.mockResolvedValue(analysisRecord());

    await analyze();
    expect(usage.reserve).toHaveBeenCalledTimes(1);
    expect(usage.release).not.toHaveBeenCalled();

    expect(repository.createAnalysis).toHaveBeenCalledWith(
      expect.objectContaining({ model: 'claude-haiku-5-5' }),
    );
  });

  it.each([
    ['reserve', () => service.reserve(otherUserId, 'analysis-1', {})],
    ['selectTerm', () => service.selectTerm(otherUserId, 'analysis-1', {})],
    ['finalize', () => service.finalize(otherUserId, 'analysis-1', {})],
    [
      'switchKind',
      () =>
        service.switchKind(otherUserId, 'analysis-1', {
          kind: 'vocabulary',
          context: analysisContext,
        }),
    ],
  ])(
    'answers ANALYSIS_NOT_FOUND when %s is called for a draft of another user',
    async (_name, call) => {
      // What the repository answers for an id that belongs to someone else.
      repository.findAnalysis.mockResolvedValue(null);

      await expect(call()).rejects.toMatchObject({
        status: HttpStatus.NOT_FOUND,
        response: { code: 'ANALYSIS_NOT_FOUND' },
      });
      expect(repository.findAnalysis).toHaveBeenCalledWith(
        otherUserId,
        'analysis-1',
      );
    },
  );

  it('cancel does nothing for a draft of another user', async () => {
    repository.findAnalysis.mockResolvedValue(null);

    await expect(
      service.cancel(otherUserId, 'analysis-1'),
    ).resolves.toBeUndefined();

    expect(repository.findAnalysis).toHaveBeenCalledWith(
      otherUserId,
      'analysis-1',
    );
    expect(repository.deleteDraft).not.toHaveBeenCalled();
    expect(storage.delete).not.toHaveBeenCalled();
  });

  it('keeps the screenshot file when finalize wins during cancellation', async () => {
    repository.findAnalysis.mockResolvedValue(analysisRecord());
    // The repository rechecks under its lock and finds the confirmed item.
    repository.deleteDraft.mockResolvedValue(null);

    await expect(service.cancel(userId, 'analysis-1')).resolves.toBeUndefined();

    expect(repository.deleteDraft).toHaveBeenCalledWith(userId, 'analysis-1');
    expect(storage.delete).not.toHaveBeenCalled();
  });

  it('deletes an expired unconfirmed duplicate so the same image can be analyzed again', async () => {
    repository.findDuplicate.mockResolvedValue(
      analysisRecord({ expiresAt: new Date(Date.now() - 1_000) }),
    );
    repository.deleteDraft.mockResolvedValue('shot.jpg');
    agent.analyze.mockResolvedValue({
      extraction: calendarExtraction,
      model: 'gemini-test-model',
      attemptCount: 1,
    });
    repository.createAnalysis.mockResolvedValue(analysisRecord());

    await analyze();

    expect(repository.deleteDraft).toHaveBeenCalledWith(userId, 'analysis-1');
    expect(agent.analyze).toHaveBeenCalled();
  });

  it('stores a vocabulary analysis carrying every candidate card', async () => {
    agent.analyze.mockResolvedValue({
      extraction: vocabularyExtraction,
      model: 'gemini-test-model',
      attemptCount: 1,
    });
    repository.createAnalysis.mockImplementation(
      (input: { draft: unknown; kind: AnalysisKind }) =>
        Promise.resolve(
          analysisRecord({ kind: input.kind, draft: input.draft as object }),
        ),
    );

    await expect(analyze()).resolves.toMatchObject({
      outcome: 'draft',
      kind: 'vocabulary',
      draft: {
        sourceSentence: 'The proposal was met with considerable skepticism.',
        selectedTerm: null,
        candidates: [
          { term: 'proposal', origin: 'detected' },
          { term: 'skepticism', pronunciation: '/ˈskɛp.tɪ.sɪ.zəm/' },
        ],
      },
    });

    expect(repository.createAnalysis).toHaveBeenCalledWith(
      expect.objectContaining({ kind: AnalysisKind.VOCABULARY }),
    );
  });

  it('stores a place analysis with every place the agent found', async () => {
    agent.analyze.mockResolvedValue({
      extraction: placeExtraction,
      model: 'gemini-test-model',
      attemptCount: 1,
    });
    repository.createAnalysis.mockImplementation(
      (input: { draft: unknown; kind: AnalysisKind }) =>
        Promise.resolve(
          analysisRecord({ kind: input.kind, draft: input.draft as object }),
        ),
    );

    await expect(analyze()).resolves.toMatchObject({
      outcome: 'draft',
      kind: 'place',
      draft: { candidates: [lumen, giang] },
    });

    expect(repository.createAnalysis).toHaveBeenCalledWith(
      expect.objectContaining({
        kind: AnalysisKind.PLACE,
        detectedKinds: [AnalysisKind.PLACE],
      }),
    );
  });

  it('stores a contact analysis, and the address on the card as another kind', async () => {
    agent.analyze.mockResolvedValue({
      extraction: { ...contactExtraction, alternativeKinds: ['place'] },
      model: 'gemini-test-model',
      attemptCount: 1,
    });
    repository.createAnalysis.mockImplementation(
      (input: {
        draft: unknown;
        kind: AnalysisKind;
        detectedKinds: AnalysisKind[];
      }) =>
        Promise.resolve(
          analysisRecord({
            kind: input.kind,
            draft: input.draft as object,
            detectedKinds: input.detectedKinds,
          }),
        ),
    );

    await expect(analyze()).resolves.toMatchObject({
      outcome: 'draft',
      kind: 'contact',
      draft: { candidates: [anna] },
      alternativeKinds: ['place'],
    });

    expect(repository.createAnalysis).toHaveBeenCalledWith(
      expect.objectContaining({
        kind: AnalysisKind.CONTACT,
        detectedKinds: [AnalysisKind.CONTACT, AnalysisKind.PLACE],
      }),
    );
  });

  // A contact with a name only is nothing the Contacts form can use. The
  // agent runs again for it, and the user does not see an empty draft.
  it('lets the agent retry a place or a contact extraction with nothing usable', async () => {
    let validate: ExtractionValidator | undefined;
    agent.analyze.mockImplementation(
      (
        _bytes: Buffer,
        _mimeType: string,
        _context: unknown,
        validator?: ExtractionValidator,
      ) => {
        validate = validator;
        return Promise.resolve({
          extraction: placeExtraction,
          model: 'gemini-test-model',
          attemptCount: 1,
        });
      },
    );
    repository.createAnalysis.mockResolvedValue(
      analysisRecord({
        kind: AnalysisKind.PLACE,
        draft: { candidates: [lumen] },
      }),
    );

    await analyze();

    expect(() =>
      validate?.({
        ...placeExtraction,
        places: [],
      } as unknown as AgentExtraction),
    ).toThrow(InvalidAgentOutputError);
    expect(() =>
      validate?.({
        ...contactExtraction,
        contacts: [{ ...anna, phones: [], emails: [] }],
      } as unknown as AgentExtraction),
    ).toThrow(InvalidAgentOutputError);
    expect(() =>
      validate?.(placeExtraction as unknown as AgentExtraction),
    ).not.toThrow();
    expect(() =>
      validate?.(contactExtraction as unknown as AgentExtraction),
    ).not.toThrow();
  });

  // The row created above owns the file. Deleting it on a later failure leaves
  // the analysis and screenshot rows pointing at nothing.
  it('keeps the screenshot of the analysis it just stored when mapping fails', async () => {
    agent.analyze.mockResolvedValue({
      extraction: calendarExtraction,
      model: 'gemini-test-model',
      attemptCount: 1,
    });
    repository.createAnalysis.mockResolvedValue(
      analysisRecord({ draft: { title: 5 } }),
    );

    await expect(analyze()).rejects.toThrow();

    expect(storage.delete).not.toHaveBeenCalled();
    // Only the lookup before the write; a second one would find our own row.
    expect(repository.findDuplicate).toHaveBeenCalledTimes(1);
  });

  // Emptiness is only knowable here, but it has to be judged where the agent
  // can still retry, so the check travels to the agent as a validator.
  it('lets the agent retry a vocabulary extraction with nothing selectable', async () => {
    let validate: ExtractionValidator | undefined;
    agent.analyze.mockImplementation(
      (
        _bytes: Buffer,
        _mimeType: string,
        _context: unknown,
        validator?: ExtractionValidator,
      ) => {
        validate = validator;
        return Promise.resolve({
          extraction: vocabularyExtraction,
          model: 'gemini-test-model',
          attemptCount: 1,
        });
      },
    );
    repository.createAnalysis.mockResolvedValue(
      analysisRecord({ kind: AnalysisKind.VOCABULARY, draft: vocabularyDraft }),
    );

    await analyze();

    expect(validate).toBeDefined();
    expect(() =>
      validate?.({
        ...vocabularyExtraction,
        candidates: [],
      } as unknown as AgentExtraction),
    ).toThrow(InvalidAgentOutputError);
    expect(() =>
      validate?.(vocabularyExtraction as unknown as AgentExtraction),
    ).not.toThrow();
    expect(() =>
      validate?.(calendarExtraction as unknown as AgentExtraction),
    ).not.toThrow();
  });

  it('deletes the stored screenshot and persists nothing for an unsupported screenshot', async () => {
    agent.analyze.mockResolvedValue({
      extraction: {
        ...calendarExtraction,
        kind: 'unsupported',
        unsupportedReason: 'unreadable',
        unsupportedMessage: null,
        title: null,
      },
      model: 'gemini-test-model',
      attemptCount: 1,
    });

    await expect(analyze()).rejects.toMatchObject({
      status: HttpStatus.UNPROCESSABLE_ENTITY,
    });

    expect(storage.delete).toHaveBeenCalledWith('new.jpg');
    expect(repository.createAnalysis).not.toHaveBeenCalled();
    // Only a scan with a result counts. The AI call stays counted.
    expect(usage.release).toHaveBeenCalledWith(ticket, 'no_result');
  });

  it('rejects reserve and finalize after the draft expires', async () => {
    repository.findAnalysis.mockResolvedValue(
      analysisRecord({ expiresAt: new Date(Date.now() - 1_000) }),
    );

    await expect(
      service.reserve(userId, 'analysis-1', reservation),
    ).rejects.toMatchObject({ status: HttpStatus.NOT_FOUND });
    await expect(
      service.finalize(userId, 'analysis-1', {
        androidCalendarId: 'cal-1',
        androidEventId: 'event-1',
      }),
    ).rejects.toBeInstanceOf(AnalysisApiException);
    expect(repository.reserve).not.toHaveBeenCalled();
    expect(repository.finalizeItem).not.toHaveBeenCalled();
  });

  it('keeps reservation and selection on the kind that supports them', async () => {
    repository.findAnalysis.mockResolvedValue(
      analysisRecord({ kind: AnalysisKind.VOCABULARY }),
    );
    await expect(
      service.reserve(userId, 'analysis-1', reservation),
    ).rejects.toMatchObject({
      status: HttpStatus.CONFLICT,
      response: { code: 'RESERVATION_NOT_SUPPORTED' },
    });

    repository.findAnalysis.mockResolvedValue(analysisRecord());
    await expect(
      service.selectTerm(userId, 'analysis-1', { term: 'skepticism' }),
    ).rejects.toMatchObject({
      status: HttpStatus.CONFLICT,
      response: { code: 'SELECTION_NOT_SUPPORTED' },
    });

    expect(vocabularySelection.selectTerm).not.toHaveBeenCalled();
  });

  it('keeps reservation and selection away from a place and a contact draft', async () => {
    for (const kind of [AnalysisKind.PLACE, AnalysisKind.CONTACT]) {
      repository.findAnalysis.mockResolvedValue(analysisRecord({ kind }));

      await expect(
        service.reserve(userId, 'analysis-1', reservation),
      ).rejects.toMatchObject({
        status: HttpStatus.CONFLICT,
        response: {
          code: 'RESERVATION_NOT_SUPPORTED',
          message: 'Only calendar drafts are reserved.',
        },
      });
      await expect(
        service.selectTerm(userId, 'analysis-1', { term: 'cafe' }),
      ).rejects.toMatchObject({
        status: HttpStatus.CONFLICT,
        response: { code: 'SELECTION_NOT_SUPPORTED' },
      });
    }

    expect(repository.reserve).not.toHaveBeenCalled();
    expect(vocabularySelection.selectTerm).not.toHaveBeenCalled();
  });

  it('returns the saved item instead of finalizing a second time', async () => {
    repository.findAnalysis.mockResolvedValue(
      analysisRecord({ status: AnalysisStatus.CONFIRMED, item }),
    );

    await expect(
      service.finalize(userId, 'analysis-1', {
        androidCalendarId: 'cal-1',
        androidEventId: 'event-1',
      }),
    ).resolves.toMatchObject({ outcome: 'existing_item', kind: 'calendar' });

    expect(items.envelopeWithFreshToken).toHaveBeenCalledWith(item);
    expect(repository.finalizeItem).not.toHaveBeenCalled();
  });

  it('finalizes a draft through the handler of its kind', async () => {
    repository.findAnalysis.mockResolvedValue(
      analysisRecord({ kind: AnalysisKind.VOCABULARY, draft: vocabularyDraft }),
    );
    repository.finalizeItem.mockResolvedValue(item);

    await service.finalize(userId, 'analysis-1', {
      term: ' skepticism ',
      definition: 'Doubt.',
      partOfSpeech: null,
      pronunciation: null,
      example: null,
    });

    expect(repository.finalizeItem).toHaveBeenCalledWith({
      analysisId: 'analysis-1',
      kind: AnalysisKind.VOCABULARY,
      externalId: null,
      payload: {
        term: 'skepticism',
        definition: 'Doubt.',
        partOfSpeech: null,
        pronunciation: null,
        example: null,
        sourceSentence: 'The proposal was met with considerable skepticism.',
      },
    });
    expect(items.envelopeWithFreshToken).toHaveBeenCalledWith(item);
  });

  // The user chose the second place of the draft and changed its address.
  // The values of the request are stored, not the first place of the draft.
  it('finalizes a place draft with the values of the request', async () => {
    repository.findAnalysis.mockResolvedValue(
      analysisRecord({
        kind: AnalysisKind.PLACE,
        draft: { candidates: [lumen, giang] },
      }),
    );
    repository.finalizeItem.mockResolvedValue(item);

    await service.finalize(userId, 'analysis-1', {
      name: ' Giang Cafe ',
      address: '39 Nguyen Huu Huan',
      note: ' ',
    });

    expect(repository.finalizeItem).toHaveBeenCalledWith({
      analysisId: 'analysis-1',
      kind: AnalysisKind.PLACE,
      externalId: null,
      payload: {
        name: 'Giang Cafe',
        address: '39 Nguyen Huu Huan',
        note: null,
      },
    });
    expect(items.envelopeWithFreshToken).toHaveBeenCalledWith(item);
  });

  it('finalizes a contact draft with the values of the request', async () => {
    repository.findAnalysis.mockResolvedValue(
      analysisRecord({
        kind: AnalysisKind.CONTACT,
        draft: { candidates: [anna] },
      }),
    );
    repository.finalizeItem.mockResolvedValue(item);

    await service.finalize(userId, 'analysis-1', {
      ...anna,
      jobTitle: ' ',
      phones: ['+84 90 555 0109', ''],
    });

    expect(repository.finalizeItem).toHaveBeenCalledWith({
      analysisId: 'analysis-1',
      kind: AnalysisKind.CONTACT,
      externalId: null,
      payload: { ...anna, jobTitle: null, phones: ['+84 90 555 0109'] },
    });
  });

  it('stores nothing for a place or a contact body that is not valid', async () => {
    repository.findAnalysis.mockResolvedValue(
      analysisRecord({
        kind: AnalysisKind.PLACE,
        draft: { candidates: [lumen] },
      }),
    );
    await expect(
      service.finalize(userId, 'analysis-1', {
        name: null,
        address: ' ',
        note: 'Egg coffee',
      }),
    ).rejects.toMatchObject({
      status: HttpStatus.UNPROCESSABLE_ENTITY,
      response: { code: 'INVALID_PLACE_DRAFT' },
    });

    repository.findAnalysis.mockResolvedValue(
      analysisRecord({
        kind: AnalysisKind.CONTACT,
        draft: { candidates: [anna] },
      }),
    );
    await expect(
      service.finalize(userId, 'analysis-1', { ...anna, phones: ['call me'] }),
    ).rejects.toMatchObject({
      status: HttpStatus.UNPROCESSABLE_ENTITY,
      response: {
        code: 'INVALID_CONTACT_DRAFT',
        fieldErrors: { 'phones.0': 'This is not a phone number.' },
      },
    });

    expect(repository.finalizeItem).not.toHaveBeenCalled();
  });

  // The second request of a double tap. The first one stored the item.
  it('returns the saved place for a second finalize', async () => {
    repository.findAnalysis.mockResolvedValue(
      analysisRecord({
        kind: AnalysisKind.PLACE,
        status: AnalysisStatus.CONFIRMED,
        item,
      }),
    );

    await service.finalize(userId, 'analysis-1', lumen);

    expect(items.envelopeWithFreshToken).toHaveBeenCalledWith(item);
    expect(repository.finalizeItem).not.toHaveBeenCalled();
  });

  it('stores the kinds the agent detected, its own choice first', async () => {
    agent.analyze.mockResolvedValue({
      extraction: {
        ...calendarExtraction,
        alternativeKinds: ['vocabulary', 'calendar'],
      },
      model: 'gemini-test-model',
      attemptCount: 1,
    });
    repository.createAnalysis.mockResolvedValue(analysisRecord());

    await analyze();

    expect(repository.createAnalysis).toHaveBeenCalledWith(
      expect.objectContaining({
        kind: AnalysisKind.CALENDAR,
        detectedKinds: [AnalysisKind.CALENDAR, AnalysisKind.VOCABULARY],
      }),
    );
  });

  it('adds the kinds the user can switch to, to a draft answer', async () => {
    repository.findDuplicate.mockResolvedValue(
      analysisRecord({
        detectedKinds: [AnalysisKind.CALENDAR, AnalysisKind.VOCABULARY],
      }),
    );

    await expect(analyze()).resolves.toMatchObject({
      kind: 'calendar',
      alternativeKinds: ['vocabulary'],
    });

    repository.findDuplicate.mockResolvedValue(analysisRecord());

    await expect(analyze()).resolves.toMatchObject({ alternativeKinds: [] });
  });

  it('switches a draft through the switch service and answers the new draft', async () => {
    repository.findAnalysis.mockResolvedValue(analysisRecord());
    storage.read.mockResolvedValue(Buffer.from('img'));
    agent.analyzeAs.mockResolvedValue({
      extraction: vocabularyExtraction,
      model: 'gemini-test-model',
      attemptCount: 1,
    });
    repository.switchKind.mockImplementation(
      (input: { kind: AnalysisKind; draft: object; otherDrafts: object }) =>
        Promise.resolve(
          analysisRecord({
            kind: input.kind,
            draft: input.draft,
            otherDrafts: input.otherDrafts,
          }),
        ),
    );

    await expect(switchTo('vocabulary')).resolves.toMatchObject({
      outcome: 'draft',
      kind: 'vocabulary',
      reused: false,
      analysisId: 'analysis-1',
      draft: { candidates: [{ term: 'proposal' }, { term: 'skepticism' }] },
      alternativeKinds: ['calendar'],
    });
  });

  it('rejects a switch to a kind Remnas does not have', async () => {
    for (const body of [
      { kind: 'recipe', context: analysisContext },
      { context: analysisContext },
      null,
    ]) {
      await expect(
        service.switchKind(userId, 'analysis-1', body),
      ).rejects.toMatchObject({
        status: HttpStatus.BAD_REQUEST,
        response: { code: 'INVALID_KIND' },
      });
    }
    expect(repository.findAnalysis).not.toHaveBeenCalled();
  });

  it.each([{ timeZone: 'Mars/Olympus' }, { language: 'fr' }])(
    'rejects a switch with no usable context: %p',
    async (change) => {
      await expect(
        service.switchKind(userId, 'analysis-1', {
          kind: 'vocabulary',
          context: { ...analysisContext, ...change },
        }),
      ).rejects.toMatchObject({
        status: HttpStatus.BAD_REQUEST,
        response: { code: 'INVALID_ANALYSIS_CONTEXT' },
      });
    },
  );

  it('refuses a switch on a confirmed analysis', async () => {
    repository.findAnalysis.mockResolvedValue(
      analysisRecord({ status: AnalysisStatus.CONFIRMED, item }),
    );

    await expect(switchTo('vocabulary')).rejects.toMatchObject({
      status: HttpStatus.CONFLICT,
      response: { code: 'ITEM_ALREADY_CONFIRMED' },
    });
    expect(agent.analyzeAs).not.toHaveBeenCalled();
  });

  it('refuses a switch on an expired draft', async () => {
    repository.findAnalysis.mockResolvedValue(
      analysisRecord({ expiresAt: new Date(Date.now() - 1_000) }),
    );

    await expect(switchTo('vocabulary')).rejects.toMatchObject({
      status: HttpStatus.NOT_FOUND,
      response: { code: 'ANALYSIS_NOT_FOUND' },
    });
    expect(agent.analyzeAs).not.toHaveBeenCalled();
  });

  // The stored screenshot stays: the draft is still valid, only the switch failed.
  it('maps a failed agent call on a switch like on an analysis', async () => {
    repository.findAnalysis.mockResolvedValue(analysisRecord());
    storage.read.mockResolvedValue(Buffer.from('img'));

    const timeout = new Error('timed out');
    timeout.name = 'TimeoutError';
    agent.analyzeAs.mockRejectedValueOnce(timeout);
    await expect(switchTo('vocabulary')).rejects.toMatchObject({
      status: HttpStatus.GATEWAY_TIMEOUT,
      response: { code: 'ANALYSIS_TIMEOUT' },
    });

    agent.analyzeAs.mockRejectedValueOnce(new Error('boom'));
    await expect(switchTo('vocabulary')).rejects.toMatchObject({
      status: HttpStatus.BAD_GATEWAY,
      response: { code: 'ANALYSIS_UNAVAILABLE' },
    });

    expect(storage.delete).not.toHaveBeenCalled();
    expect(repository.switchKind).not.toHaveBeenCalled();
  });

  it('refuses to cancel a confirmed analysis', async () => {
    repository.findAnalysis.mockResolvedValue(
      analysisRecord({ status: AnalysisStatus.CONFIRMED, item }),
    );

    await expect(service.cancel(userId, 'analysis-1')).rejects.toMatchObject({
      status: HttpStatus.CONFLICT,
    });
    expect(repository.deleteDraft).not.toHaveBeenCalled();
  });

  it('purges expired drafts of either kind with their screenshots', async () => {
    repository.expiredDrafts.mockResolvedValue([
      analysisRecord({ id: 'analysis-1' }),
      analysisRecord({
        id: 'analysis-2',
        userId: otherUserId,
        kind: AnalysisKind.VOCABULARY,
      }),
    ]);
    repository.deleteDraft.mockResolvedValueOnce('one.jpg');
    repository.deleteDraft.mockResolvedValueOnce('two.jpg');

    await expect(service.purgeExpiredDrafts()).resolves.toBe(2);

    // The cleanup job has no request user. Each draft is deleted as its owner.
    expect(repository.deleteDraft).toHaveBeenCalledWith(userId, 'analysis-1');
    expect(repository.deleteDraft).toHaveBeenCalledWith(
      otherUserId,
      'analysis-2',
    );
    expect(storage.delete).toHaveBeenCalledWith('one.jpg');
    expect(storage.delete).toHaveBeenCalledWith('two.jpg');
  });
});
