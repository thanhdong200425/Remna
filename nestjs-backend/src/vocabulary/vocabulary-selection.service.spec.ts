import { HttpStatus } from '@nestjs/common';
import type { LangChainAnalysisAgent } from '../analysis/analysis-agent.service';
import type {
  AnalysisRecord,
  AnalysisRepository,
} from '../analysis/analysis.repository';
import { AnalysisKind, AnalysisStatus } from '../generated/prisma/client';
import { VocabularyDraftService } from './vocabulary-draft.service';
import { VocabularySelectionService } from './vocabulary-selection.service';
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

  const service = new VocabularySelectionService(
    repository as unknown as AnalysisRepository,
    new VocabularyDraftService(),
    agent as unknown as LangChainAnalysisAgent,
  );

  beforeEach(() => {
    jest.resetAllMocks();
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

    expect(agent.defineTerm).toHaveBeenCalledWith(
      'considerable',
      'The proposal was met with considerable skepticism.',
    );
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
  });
});
