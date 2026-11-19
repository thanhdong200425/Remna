import { HttpStatus } from '@nestjs/common';
import { CalendarDraftService } from '../calendar/calendar-draft.service';
import { CalendarHandler } from '../calendar/calendar.handler';
import { ContactDraftService } from '../contact/contact-draft.service';
import { ContactHandler } from '../contact/contact.handler';
import { AnalysisKind, AnalysisStatus } from '../generated/prisma/client';
import { KindRegistry } from '../items/kind-registry';
import { PlaceDraftService } from '../place/place-draft.service';
import { PlaceHandler } from '../place/place.handler';
import { VocabularyDraftService } from '../vocabulary/vocabulary-draft.service';
import { VocabularyHandler } from '../vocabulary/vocabulary.handler';
import {
  type ExtractionValidator,
  InvalidAgentOutputError,
  type LangChainAnalysisAgent,
} from './analysis-agent.service';
import type { AnalysisRecord, AnalysisRepository } from './analysis.repository';
import type { AgentExtraction } from './analysis.schemas';
import type { ImageStorageService } from './image-storage.service';
import type { ScanUsageService } from '../usage/scan-usage.service';
import { AnalysisApiException } from './analysis-api.exception';
import { KindSwitchService } from './kind-switch.service';

const context = {
  now: '2026-09-01T12:00:00+07:00',
  timeZone: 'Asia/Ho_Chi_Minh',
  locale: 'en-VN',
  language: 'en' as const,
};

const userId = '7f1c2c1e-2f0b-4c59-9a55-0f6f5f3f6a01';

const calendarDraft = {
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
} as unknown as AgentExtraction;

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
      term: 'skepticism',
      surfaceForm: 'skepticism',
      definition: 'An attitude of doubting whether something is true.',
      partOfSpeech: 'noun',
      pronunciation: null,
      example: null,
    },
  ],
} as unknown as AgentExtraction;

const unsupportedExtraction = {
  ...calendarExtraction,
  kind: 'unsupported',
  unsupportedReason: 'not_supported',
  title: null,
} as unknown as AgentExtraction;

const placeDraft = {
  candidates: [{ name: 'Pho Garden', address: '12 Le Loi Street', note: null }],
};

const placeExtraction = {
  ...calendarExtraction,
  kind: 'place',
  title: null,
  places: placeDraft.candidates,
} as unknown as AgentExtraction;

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
    draft: calendarDraft,
    reservedDraft: null,
    detectedKinds: [AnalysisKind.CALENDAR],
    otherDrafts: {},
    switchLockedUntil: null,
    sample: false,
    createdAt: new Date('2026-09-02T00:00:00.000Z'),
    updatedAt: new Date('2026-09-02T00:00:00.000Z'),
    expiresAt: new Date(Date.now() + 60_000),
    screenshot: {
      id: 'shot-1',
      userId,
      sha256: 'abc',
      mimeType: 'image/png',
      byteSize: 12,
      width: 1,
      height: 1,
      storageKey: 'shot.png',
      accessTokenHash: 'hash',
      createdAt: new Date('2026-09-02T00:00:00.000Z'),
      purgeAt: null,
    },
    item: null,
    ...overrides,
  };
}

describe(KindSwitchService.name, () => {
  const repository = {
    reserve: jest.fn(),
    switchKind: jest.fn(),
    rememberMissingKind: jest.fn(),
    findAnalysis: jest.fn(),
    lockKindSwitch: jest.fn(),
    unlockKindSwitch: jest.fn(),
  };
  const lockedUntil = new Date('2026-09-02T00:03:00.000Z');
  const storage = { read: jest.fn() };
  const agent = { analyzeAs: jest.fn() };
  const usage = {
    reserve: jest.fn(),
    reserveSampleSwitch: jest.fn(),
    release: jest.fn(),
  };
  const ticket = {
    type: 'weekly',
    userId,
    weekStart: new Date('2026-10-12T00:00:00.000Z'),
  };

  const calendar = new CalendarHandler(
    repository as unknown as AnalysisRepository,
    new CalendarDraftService(),
  );
  const vocabulary = new VocabularyHandler(new VocabularyDraftService());
  const place = new PlaceHandler(new PlaceDraftService());
  const contact = new ContactHandler(new ContactDraftService());
  const service = new KindSwitchService(
    repository as unknown as AnalysisRepository,
    storage as unknown as ImageStorageService,
    new KindRegistry([calendar, vocabulary, place, contact]),
    usage as unknown as ScanUsageService,
    agent as unknown as LangChainAnalysisAgent,
  );

  beforeEach(() => {
    jest.resetAllMocks();
    usage.reserve.mockResolvedValue(ticket);
    usage.reserveSampleSwitch.mockResolvedValue({
      ...ticket,
      type: 'sample_switch',
    });
    storage.read.mockResolvedValue(Buffer.from('img'));
    repository.switchKind.mockResolvedValue(
      analysisRecord({ kind: AnalysisKind.VOCABULARY }),
    );
    // The lock is free, and nothing changed between the first read and the lock.
    repository.lockKindSwitch.mockResolvedValue(lockedUntil);
    repository.findAnalysis.mockResolvedValue(analysisRecord());
  });

  // The app repeats a switch whose answer it never received.
  it('returns the same analysis for the current kind, with no agent call', async () => {
    const analysis = analysisRecord();

    await expect(service.switchTo(analysis, calendar, context)).resolves.toBe(
      analysis,
    );

    expect(agent.analyzeAs).not.toHaveBeenCalled();
    expect(repository.switchKind).not.toHaveBeenCalled();
  });

  it('runs the agent once and keeps the old draft under its kind', async () => {
    agent.analyzeAs.mockResolvedValue({
      extraction: vocabularyExtraction,
      attemptCount: 1,
    });

    await service.switchTo(analysisRecord(), vocabulary, context);

    expect(storage.read).toHaveBeenCalledWith('shot.png');
    expect(agent.analyzeAs).toHaveBeenCalledWith(
      'vocabulary',
      Buffer.from('img'),
      'image/png',
      context,
      expect.any(Function),
    );
    expect(repository.switchKind).toHaveBeenCalledWith({
      userId,
      id: 'analysis-1',
      fromKind: AnalysisKind.CALENDAR,
      kind: AnalysisKind.VOCABULARY,
      draft: vocabularyDraft,
      otherDrafts: { calendar: calendarDraft },
    });
    // A switch with a result costs one scan.
    expect(usage.reserve).toHaveBeenCalledWith(userId, { sample: false });
    expect(usage.release).not.toHaveBeenCalled();
  });

  it('calls no agent when the user has no scan left', async () => {
    const limit = new Error('SCAN_LIMIT_REACHED');
    usage.reserve.mockRejectedValue(limit);

    await expect(
      service.switchTo(analysisRecord(), vocabulary, context),
    ).rejects.toBe(limit);

    expect(agent.analyzeAs).not.toHaveBeenCalled();
    expect(repository.unlockKindSwitch).toHaveBeenCalled();
  });

  it('takes no scan for a switch on a free onboarding sample', async () => {
    repository.findAnalysis.mockResolvedValue(analysisRecord({ sample: true }));
    agent.analyzeAs.mockResolvedValue({
      extraction: vocabularyExtraction,
      attemptCount: 1,
    });

    await service.switchTo(
      analysisRecord({ sample: true }),
      vocabulary,
      context,
    );

    expect(usage.reserve).not.toHaveBeenCalled();
    expect(usage.reserveSampleSwitch).toHaveBeenCalledWith(userId);
    expect(agent.analyzeAs).toHaveBeenCalledTimes(1);
  });

  it('does not call the AI for a sample switch over the independent limit', async () => {
    repository.findAnalysis.mockResolvedValue(analysisRecord({ sample: true }));
    const limit = new AnalysisApiException(
      429,
      'SAMPLE_LIMIT_REACHED',
      'Sample limit reached.',
    );
    usage.reserveSampleSwitch.mockRejectedValue(limit);

    await expect(
      service.switchTo(analysisRecord({ sample: true }), vocabulary, context),
    ).rejects.toBe(limit);

    expect(agent.analyzeAs).not.toHaveBeenCalled();
    expect(repository.unlockKindSwitch).toHaveBeenCalled();
  });

  // An invitation with a street address: the chips offer "Place".
  it('switches an event draft to a place', async () => {
    agent.analyzeAs.mockResolvedValue({
      extraction: placeExtraction,
      attemptCount: 1,
    });

    await service.switchTo(analysisRecord(), place, context);

    expect(agent.analyzeAs).toHaveBeenCalledWith(
      'place',
      Buffer.from('img'),
      'image/png',
      context,
      expect.any(Function),
    );
    expect(repository.switchKind).toHaveBeenCalledWith({
      userId,
      id: 'analysis-1',
      fromKind: AnalysisKind.CALENDAR,
      kind: AnalysisKind.PLACE,
      draft: placeDraft,
      otherDrafts: { calendar: calendarDraft },
    });
  });

  // "Contact" from the More sheet, on a screenshot with no phone and no email.
  it('stores null when the screenshot holds no contact', async () => {
    agent.analyzeAs.mockResolvedValue({
      extraction: unsupportedExtraction,
      attemptCount: 1,
    });

    await expect(
      service.switchTo(analysisRecord(), contact, context),
    ).rejects.toMatchObject({ response: { code: 'KIND_NOT_FOUND' } });

    expect(repository.rememberMissingKind).toHaveBeenCalledWith(
      userId,
      'analysis-1',
      { contact: null },
    );
    expect(repository.switchKind).not.toHaveBeenCalled();
    // Only a switch with a result counts. The AI call stays counted.
    expect(usage.release).toHaveBeenCalledWith(ticket, 'no_result');
  });

  it('uses the stored draft on a switch back, with no agent call', async () => {
    const analysis = analysisRecord({
      sample: true,
      kind: AnalysisKind.VOCABULARY,
      draft: vocabularyDraft,
      otherDrafts: { calendar: calendarDraft },
    });

    await service.switchTo(analysis, calendar, context);

    expect(agent.analyzeAs).not.toHaveBeenCalled();
    expect(usage.reserve).not.toHaveBeenCalled();
    expect(usage.reserveSampleSwitch).not.toHaveBeenCalled();
    expect(repository.switchKind).toHaveBeenCalledWith({
      userId,
      id: 'analysis-1',
      fromKind: AnalysisKind.VOCABULARY,
      kind: AnalysisKind.CALENDAR,
      draft: calendarDraft,
      otherDrafts: { vocabulary: vocabularyDraft },
    });
  });

  it.each([
    ['unsupported', unsupportedExtraction],
    ['another kind', calendarExtraction],
  ])(
    'answers KIND_NOT_FOUND and remembers it when the agent answers %s',
    async (_name, extraction) => {
      agent.analyzeAs.mockResolvedValue({ extraction, attemptCount: 1 });

      await expect(
        service.switchTo(analysisRecord(), vocabulary, context),
      ).rejects.toMatchObject({
        status: HttpStatus.UNPROCESSABLE_ENTITY,
        response: { code: 'KIND_NOT_FOUND' },
      });

      expect(repository.rememberMissingKind).toHaveBeenCalledWith(
        userId,
        'analysis-1',
        { vocabulary: null },
      );
      expect(repository.switchKind).not.toHaveBeenCalled();
    },
  );

  it('answers KIND_NOT_FOUND from memory, with no agent call', async () => {
    const analysis = analysisRecord({ otherDrafts: { vocabulary: null } });

    await expect(
      service.switchTo(analysis, vocabulary, context),
    ).rejects.toMatchObject({ response: { code: 'KIND_NOT_FOUND' } });

    expect(storage.read).not.toHaveBeenCalled();
    expect(agent.analyzeAs).not.toHaveBeenCalled();
    expect(repository.rememberMissingKind).not.toHaveBeenCalled();
  });

  // A confirm or another switch finished while the agent was running.
  it('answers DRAFT_CHANGED when the update matches no row', async () => {
    agent.analyzeAs.mockResolvedValue({
      extraction: vocabularyExtraction,
      attemptCount: 1,
    });
    repository.switchKind.mockResolvedValue(null);

    await expect(
      service.switchTo(analysisRecord(), vocabulary, context),
    ).rejects.toMatchObject({
      status: HttpStatus.CONFLICT,
      response: { code: 'DRAFT_CHANGED' },
    });
  });

  describe('requests at the same moment', () => {
    const answer = { extraction: vocabularyExtraction, attemptCount: 1 };

    it('takes the lock before the agent call, and gives it back after', async () => {
      agent.analyzeAs.mockResolvedValue(answer);

      await service.switchTo(analysisRecord(), vocabulary, context);

      expect(repository.lockKindSwitch).toHaveBeenCalledWith(
        userId,
        'analysis-1',
        expect.any(Date),
        expect.any(Date),
      );
      const [, , now, until] = repository.lockKindSwitch.mock.calls[0] as [
        string,
        string,
        Date,
        Date,
      ];
      // Longer than the longest agent call: two attempts of 60 s.
      expect(until.getTime() - now.getTime()).toBeGreaterThan(120_000);
      expect(
        repository.lockKindSwitch.mock.invocationCallOrder[0],
      ).toBeLessThan(agent.analyzeAs.mock.invocationCallOrder[0]);
      expect(repository.unlockKindSwitch).toHaveBeenCalledWith(
        userId,
        'analysis-1',
        lockedUntil,
      );
    });

    it('takes no lock for a stored draft', async () => {
      const analysis = analysisRecord({
        kind: AnalysisKind.VOCABULARY,
        draft: vocabularyDraft,
        otherDrafts: { calendar: calendarDraft },
      });

      await service.switchTo(analysis, calendar, context);

      expect(repository.lockKindSwitch).not.toHaveBeenCalled();
      expect(repository.unlockKindSwitch).not.toHaveBeenCalled();
    });

    it('answers KIND_SWITCH_IN_PROGRESS when another request holds the lock, with no agent call', async () => {
      repository.lockKindSwitch.mockResolvedValue(null);

      await expect(
        service.switchTo(analysisRecord(), vocabulary, context),
      ).rejects.toMatchObject({
        status: HttpStatus.CONFLICT,
        response: { code: 'KIND_SWITCH_IN_PROGRESS' },
      });

      expect(storage.read).not.toHaveBeenCalled();
      expect(agent.analyzeAs).not.toHaveBeenCalled();
      expect(repository.switchKind).not.toHaveBeenCalled();
      // The lock belongs to the other request.
      expect(repository.unlockKindSwitch).not.toHaveBeenCalled();
    });

    // The first request finished between this request's read and its lock.
    it('reads the draft again after it takes the lock, and returns a draft that is on the kind already', async () => {
      const switched = analysisRecord({
        kind: AnalysisKind.VOCABULARY,
        draft: vocabularyDraft,
        otherDrafts: { calendar: calendarDraft },
      });
      repository.findAnalysis.mockResolvedValue(switched);

      await expect(
        service.switchTo(analysisRecord(), vocabulary, context),
      ).resolves.toBe(switched);

      expect(repository.findAnalysis).toHaveBeenCalledWith(
        userId,
        'analysis-1',
      );
      expect(agent.analyzeAs).not.toHaveBeenCalled();
      expect(repository.switchKind).not.toHaveBeenCalled();
      expect(repository.unlockKindSwitch).toHaveBeenCalledTimes(1);
    });

    it('reads the draft again after it takes the lock, and uses a draft another request stored', async () => {
      repository.findAnalysis.mockResolvedValue(
        analysisRecord({ otherDrafts: { vocabulary: vocabularyDraft } }),
      );

      await service.switchTo(analysisRecord(), vocabulary, context);

      expect(agent.analyzeAs).not.toHaveBeenCalled();
      expect(repository.switchKind).toHaveBeenCalledWith(
        expect.objectContaining({
          kind: AnalysisKind.VOCABULARY,
          draft: vocabularyDraft,
          otherDrafts: { calendar: calendarDraft },
        }),
      );
    });

    it('reads the draft again after it takes the lock, and answers KIND_NOT_FOUND another request stored', async () => {
      repository.findAnalysis.mockResolvedValue(
        analysisRecord({ otherDrafts: { vocabulary: null } }),
      );

      await expect(
        service.switchTo(analysisRecord(), vocabulary, context),
      ).rejects.toMatchObject({ response: { code: 'KIND_NOT_FOUND' } });

      expect(agent.analyzeAs).not.toHaveBeenCalled();
      expect(repository.unlockKindSwitch).toHaveBeenCalledTimes(1);
    });

    it.each([
      ['was deleted', null],
      ['was confirmed', analysisRecord({ status: AnalysisStatus.CONFIRMED })],
    ])(
      'answers DRAFT_CHANGED with no agent call when the draft %s before the lock',
      async (_name, fresh) => {
        repository.findAnalysis.mockResolvedValue(fresh);

        await expect(
          service.switchTo(analysisRecord(), vocabulary, context),
        ).rejects.toMatchObject({ response: { code: 'DRAFT_CHANGED' } });

        expect(agent.analyzeAs).not.toHaveBeenCalled();
        expect(repository.unlockKindSwitch).toHaveBeenCalledTimes(1);
      },
    );

    it('gives the lock back when the agent fails', async () => {
      agent.analyzeAs.mockRejectedValue(new Error('provider down'));

      await expect(
        service.switchTo(analysisRecord(), vocabulary, context),
      ).rejects.toThrow('provider down');
      expect(usage.release).toHaveBeenCalledWith(ticket, 'server_error');

      expect(repository.unlockKindSwitch).toHaveBeenCalledWith(
        userId,
        'analysis-1',
        lockedUntil,
      );
    });

    it('gives the lock back after KIND_NOT_FOUND', async () => {
      agent.analyzeAs.mockResolvedValue({
        extraction: unsupportedExtraction,
        attemptCount: 1,
      });

      await expect(
        service.switchTo(analysisRecord(), vocabulary, context),
      ).rejects.toMatchObject({ response: { code: 'KIND_NOT_FOUND' } });

      expect(repository.unlockKindSwitch).toHaveBeenCalledTimes(1);
    });
  });

  // An answer of the asked kind with nothing usable must cost an attempt, as
  // in the first analysis. An answer of another kind means "nothing found".
  it('gives the agent the check of the asked kind', async () => {
    let validate: ExtractionValidator | undefined;
    agent.analyzeAs.mockImplementation(
      (
        _kind: string,
        _bytes: Buffer,
        _mimeType: string,
        _context: unknown,
        validator?: ExtractionValidator,
      ) => {
        validate = validator;
        return Promise.resolve({
          extraction: vocabularyExtraction,
          attemptCount: 1,
        });
      },
    );

    await service.switchTo(analysisRecord(), vocabulary, context);

    expect(() =>
      validate?.({ ...vocabularyExtraction, candidates: [] }),
    ).toThrow(InvalidAgentOutputError);
    expect(() => validate?.(vocabularyExtraction)).not.toThrow();
    expect(() => validate?.(unsupportedExtraction)).not.toThrow();
  });

  describe('alternativesOf', () => {
    it('lists the other kinds the agent saw', () => {
      expect(
        service.alternativesOf(
          analysisRecord({
            detectedKinds: [AnalysisKind.CALENDAR, AnalysisKind.VOCABULARY],
          }),
        ),
      ).toEqual(['vocabulary']);
      expect(service.alternativesOf(analysisRecord())).toEqual([]);
    });

    it('lists a kind the user extracted, and never the current kind', () => {
      expect(
        service.alternativesOf(
          analysisRecord({
            kind: AnalysisKind.VOCABULARY,
            draft: vocabularyDraft,
            otherDrafts: { calendar: calendarDraft },
          }),
        ),
      ).toEqual(['calendar']);
    });

    it('leaves out a kind that had no result, also when the agent saw it', () => {
      expect(
        service.alternativesOf(
          analysisRecord({
            detectedKinds: [AnalysisKind.CALENDAR, AnalysisKind.VOCABULARY],
            otherDrafts: { vocabulary: null },
          }),
        ),
      ).toEqual([]);
    });
  });
});
