import { HttpStatus } from '@nestjs/common';
import { CalendarDraftService } from '../calendar/calendar-draft.service';
import { CalendarHandler } from '../calendar/calendar.handler';
import { AnalysisKind, AnalysisStatus } from '../generated/prisma/client';
import { KindRegistry } from '../items/kind-registry';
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
import { KindSwitchService } from './kind-switch.service';

const context = {
  now: '2026-09-01T12:00:00+07:00',
  timeZone: 'Asia/Ho_Chi_Minh',
  locale: 'en-VN',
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
  };
  const storage = { read: jest.fn() };
  const agent = { analyzeAs: jest.fn() };

  const calendar = new CalendarHandler(
    repository as unknown as AnalysisRepository,
    new CalendarDraftService(),
  );
  const vocabulary = new VocabularyHandler(new VocabularyDraftService());
  const service = new KindSwitchService(
    repository as unknown as AnalysisRepository,
    storage as unknown as ImageStorageService,
    new KindRegistry([calendar, vocabulary]),
    agent as unknown as LangChainAnalysisAgent,
  );

  beforeEach(() => {
    jest.resetAllMocks();
    storage.read.mockResolvedValue(Buffer.from('img'));
    repository.switchKind.mockResolvedValue(
      analysisRecord({ kind: AnalysisKind.VOCABULARY }),
    );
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
  });

  it('uses the stored draft on a switch back, with no agent call', async () => {
    const analysis = analysisRecord({
      kind: AnalysisKind.VOCABULARY,
      draft: vocabularyDraft,
      otherDrafts: { calendar: calendarDraft },
    });

    await service.switchTo(analysis, calendar, context);

    expect(agent.analyzeAs).not.toHaveBeenCalled();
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
