import { HttpStatus } from '@nestjs/common';
import type { LangChainAnalysisAgent } from '../analysis/analysis-agent.service';
import type {
  AnalysisRecord,
  AnalysisRepository,
} from '../analysis/analysis.repository';
import { AnalysisKind, AnalysisStatus } from '../generated/prisma/client';
import { VocabularyDraftService } from './vocabulary-draft.service';
import { VocabularySelectionService } from './vocabulary-selection.service';
import type { WordLookupUsageService } from '../usage/word-lookup-usage.service';
import { AnalysisApiException } from '../analysis/analysis-api.exception';
import type { StoredCandidate } from './vocabulary.schemas';

const detected = (term: string): StoredCandidate => ({
  term,
  surfaceForm: term,
  definition: `The meaning of ${term}.`,
  partOfSpeech: 'noun',
  pronunciation: null,
  example: null,
  origin: 'detected',
});

const typed = (term: string): StoredCandidate => ({
  ...detected(term),
  origin: 'typed',
});

function analysisRecord(candidates: StoredCandidate[]): AnalysisRecord {
  return {
    id: 'analysis-1',
    userId: '7f1c2c1e-2f0b-4c59-9a55-0f6f5f3f6a01',
    screenshotId: 'shot-1',
    idempotencyKey: '550e8400-e29b-41d4-a716-446655440000',
    kind: AnalysisKind.VOCABULARY,
    status: AnalysisStatus.DRAFT,
    model: 'gemini-3.5-flash-lite',
    attemptCount: 1,
    draft: {
      sourceSentence: 'The proposal was met with considerable skepticism.',
      candidates,
      selectedTerm: null,
    },
    reservedDraft: null,
    detectedKinds: [AnalysisKind.VOCABULARY],
    otherDrafts: {},
    switchLockedUntil: null,
    sample: false,
    createdAt: new Date('2026-09-02T00:00:00.000Z'),
    updatedAt: new Date('2026-09-02T00:00:00.000Z'),
    expiresAt: new Date(Date.now() + 60_000),
    screenshot: {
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
    },
    item: null,
  };
}

describe(VocabularySelectionService.name, () => {
  const repository = { updateDraft: jest.fn() };
  const agent = { analyze: jest.fn(), defineTerm: jest.fn() };
  const usage = { reserve: jest.fn(), release: jest.fn() };

  const service = new VocabularySelectionService(
    repository as unknown as AnalysisRepository,
    new VocabularyDraftService(),
    agent as unknown as LangChainAnalysisAgent,
    usage as unknown as WordLookupUsageService,
  );

  beforeEach(() => {
    jest.resetAllMocks();
    usage.reserve.mockResolvedValue({
      userId: 'user',
      weekStart: new Date('2026-10-26T00:00:00Z'),
    });
    usage.release.mockResolvedValue(undefined);
    repository.updateDraft.mockImplementation((id: string, draft: unknown) =>
      Promise.resolve({ id, draft } as AnalysisRecord),
    );
  });

  it('costs no model call when the word is already on the list', async () => {
    const analysis = analysisRecord([detected('skepticism')]);

    await expect(
      service.selectTerm(analysis, { term: '  SKEPTICISM ' }),
    ).resolves.toMatchObject({
      kind: 'vocabulary',
      draft: {
        selectedTerm: 'skepticism',
        candidates: [{ origin: 'detected' }],
      },
    });

    expect(agent.defineTerm).not.toHaveBeenCalled();
    expect(usage.reserve).not.toHaveBeenCalled();
  });

  it('defines a word Remna did not list, using the stored sentence', async () => {
    agent.defineTerm.mockResolvedValue({
      found: true,
      term: 'considerable',
      surfaceForm: 'considerable',
      definition: 'Notably large in size or amount.',
      partOfSpeech: 'adjective',
      pronunciation: null,
      example: null,
    });

    await expect(
      service.selectTerm(analysisRecord([detected('skepticism')]), {
        term: 'considerable',
      }),
    ).resolves.toMatchObject({
      draft: {
        selectedTerm: 'considerable',
        candidates: [
          { term: 'skepticism', origin: 'detected' },
          { term: 'considerable', origin: 'typed' },
        ],
      },
    });

    // No language in the body: an older app gets an English definition.
    expect(agent.defineTerm).toHaveBeenCalledWith(
      'considerable',
      'The proposal was met with considerable skepticism.',
      'en',
    );
  });

  it('asks for the definition in the language of the request', async () => {
    agent.defineTerm.mockResolvedValue({
      found: true,
      term: 'considerable',
      surfaceForm: 'considerable',
      definition: 'Lớn đáng kể về kích thước hoặc số lượng.',
      partOfSpeech: 'tính từ',
      pronunciation: null,
      example: null,
    });

    await service.selectTerm(analysisRecord([detected('skepticism')]), {
      term: 'considerable',
      language: 'vi',
    });

    expect(agent.defineTerm).toHaveBeenCalledWith(
      'considerable',
      'The proposal was met with considerable skepticism.',
      'vi',
    );
  });

  it('rejects an unknown language before calling the model', async () => {
    await expect(
      service.selectTerm(analysisRecord([detected('skepticism')]), {
        term: 'considerable',
        language: 'fr',
      }),
    ).rejects.toMatchObject({
      status: HttpStatus.BAD_REQUEST,
      response: { code: 'INVALID_TERM' },
    });

    expect(agent.defineTerm).not.toHaveBeenCalled();
    expect(usage.reserve).not.toHaveBeenCalled();
  });

  it('reports a word it cannot define without touching the draft', async () => {
    agent.defineTerm.mockResolvedValue({
      found: false,
      term: null,
      surfaceForm: null,
      definition: null,
      partOfSpeech: null,
      pronunciation: null,
      example: null,
    });

    await expect(
      service.selectTerm(analysisRecord([detected('skepticism')]), {
        term: 'qqqq',
      }),
    ).rejects.toMatchObject({
      status: HttpStatus.UNPROCESSABLE_ENTITY,
      response: { code: 'TERM_NOT_DEFINABLE' },
    });

    expect(repository.updateDraft).not.toHaveBeenCalled();
    expect(usage.reserve).toHaveBeenCalledTimes(1);
    expect(usage.release).not.toHaveBeenCalled();
  });

  it('bounds the stored list by evicting the oldest typed word, never a detected one', async () => {
    agent.defineTerm.mockResolvedValue({
      found: true,
      term: 'ninth',
      surfaceForm: 'ninth',
      definition: 'The one after the eighth.',
      partOfSpeech: 'noun',
      pronunciation: null,
      example: null,
    });

    const result = (await service.selectTerm(
      analysisRecord([
        detected('one'),
        detected('two'),
        detected('three'),
        detected('four'),
        typed('five'),
        typed('six'),
        typed('seven'),
        typed('eight'),
      ]),
      { term: 'ninth' },
    )) as { draft: { candidates: StoredCandidate[] } };

    expect(result.draft.candidates).toHaveLength(8);
    expect(result.draft.candidates.map((entry) => entry.term)).toEqual([
      'one',
      'two',
      'three',
      'four',
      'six',
      'seven',
      'eight',
      'ninth',
    ]);
  });

  it('rejects a blank word before calling the model', async () => {
    await expect(
      service.selectTerm(analysisRecord([detected('skepticism')]), {
        term: '   ',
      }),
    ).rejects.toMatchObject({
      status: HttpStatus.BAD_REQUEST,
      response: { code: 'INVALID_TERM' },
    });

    expect(agent.defineTerm).not.toHaveBeenCalled();
    expect(usage.reserve).not.toHaveBeenCalled();
  });

  it('refuses a new word before calling AI when a limit is reached', async () => {
    usage.reserve.mockRejectedValue(
      new AnalysisApiException(
        429,
        'WORD_LOOKUP_LIMIT_REACHED',
        'Limit reached.',
      ),
    );
    await expect(
      service.selectTerm(analysisRecord([detected('one')]), { term: 'two' }),
    ).rejects.toMatchObject({
      response: { code: 'WORD_LOOKUP_LIMIT_REACHED' },
    });
    expect(agent.defineTerm).not.toHaveBeenCalled();
    expect(repository.updateDraft).not.toHaveBeenCalled();
    expect(usage.release).not.toHaveBeenCalled();
  });

  it.each([
    ['TimeoutError', 'ANALYSIS_TIMEOUT'],
    ['Error', 'ANALYSIS_UNAVAILABLE'],
  ])(
    'refunds one weekly lookup after %s and lets the user retry',
    async (name, code) => {
      const error = new Error('Synthetic provider failure');
      error.name = name;
      agent.defineTerm.mockRejectedValue(error);
      const analysis = analysisRecord([detected('one')]);
      await expect(
        service.selectTerm(analysis, { term: 'two' }),
      ).rejects.toMatchObject({ response: { code } });
      expect(usage.release).toHaveBeenCalledTimes(1);
      expect(usage.release).toHaveBeenCalledWith(
        await usage.reserve.mock.results[0].value,
      );
      await expect(
        service.selectTerm(analysis, { term: 'two' }),
      ).rejects.toMatchObject({ response: { code } });
      expect(agent.defineTerm).toHaveBeenCalledTimes(2);
      expect(usage.release).toHaveBeenCalledTimes(2);
    },
  );

  it('shares one AI request and budget across simultaneous case-insensitive lookups', async () => {
    let finish!: (value: unknown) => void;
    agent.defineTerm.mockReturnValue(
      new Promise((resolve) => {
        finish = resolve;
      }),
    );
    const analysis = analysisRecord([detected('one')]);
    const requests = Array.from({ length: 10 }, (_, index) =>
      service.selectTerm(analysis, { term: index % 2 ? 'two' : ' TWO ' }),
    );
    finish({
      found: true,
      term: 'two',
      surfaceForm: 'two',
      definition: 'One plus one.',
      partOfSpeech: 'noun',
      pronunciation: null,
      example: null,
    });
    const results = await Promise.all(requests);
    expect(results.every((result) => result === results[0])).toBe(true);
    expect(agent.defineTerm).toHaveBeenCalledTimes(1);
    expect(usage.reserve).toHaveBeenCalledTimes(1);
    expect(repository.updateDraft).toHaveBeenCalledTimes(1);
  });

  it('keeps simultaneous requests for separate accounts independent', async () => {
    agent.defineTerm.mockResolvedValue({ found: false });
    const first = analysisRecord([detected('one')]);
    const second = { ...first, userId: 'another-user' };
    await Promise.allSettled([
      service.selectTerm(first, { term: 'two' }),
      service.selectTerm(second, { term: 'two' }),
    ]);
    expect(agent.defineTerm).toHaveBeenCalledTimes(2);
    expect(usage.reserve).toHaveBeenCalledTimes(2);
  });

  it('refunds the weekly lookup if saving the definition fails', async () => {
    agent.defineTerm.mockResolvedValue({
      found: true,
      term: 'two',
      surfaceForm: 'two',
      definition: 'One plus one.',
      partOfSpeech: 'noun',
      pronunciation: null,
      example: null,
    });
    repository.updateDraft.mockRejectedValue(
      new Error('Synthetic database failure'),
    );
    await expect(
      service.selectTerm(analysisRecord([detected('one')]), { term: 'two' }),
    ).rejects.toThrow('Synthetic database failure');
    expect(usage.release).toHaveBeenCalledTimes(1);
  });
});
