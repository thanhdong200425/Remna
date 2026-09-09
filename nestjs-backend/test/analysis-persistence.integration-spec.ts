import { randomUUID } from 'node:crypto';
import { Test } from '@nestjs/testing';
import type { INestApplication } from '@nestjs/common';
import { AppModule } from '../src/app.module';
import { AnalysisRepository } from '../src/analysis/analysis.repository';
import type { ValidatedImage } from '../src/analysis/image-validator.service';
import { AnalysisKind, AnalysisStatus } from '../src/generated/prisma/client';
import { PrismaService } from '../src/prisma/prisma.service';

const draft = {
  sourceSentence: 'The proposal was met with considerable skepticism.',
  candidates: [
    {
      term: 'skepticism',
      surfaceForm: 'skepticism',
      definition: 'An attitude of doubting whether something is true.',
      partOfSpeech: 'noun',
      pronunciation: null,
      example: null,
      origin: 'detected' as const,
    },
  ],
  selectedTerm: null,
};

function image(sha256: string): ValidatedImage {
  return {
    bytes: Buffer.from('img'),
    mimeType: 'image/png',
    byteSize: 3,
    width: 1,
    height: 1,
    sha256,
  };
}

describe('Analysis persistence (integration)', () => {
  let app: INestApplication;
  let repository: AnalysisRepository;
  let prisma: PrismaService;
  const screenshotIds: string[] = [];

  async function createVocabularyAnalysis(overrides: {
    sha256?: string;
    idempotencyKey?: string;
    kind?: AnalysisKind;
  }) {
    const analysis = await repository.createAnalysis({
      image: image(overrides.sha256 ?? randomUUID()),
      storageKey: `${randomUUID()}.png`,
      accessTokenHash: randomUUID(),
      idempotencyKey: overrides.idempotencyKey ?? randomUUID(),
      kind: overrides.kind ?? AnalysisKind.VOCABULARY,
      model: 'gemini-3.5-flash-lite',
      attemptCount: 1,
      draft,
      expiresAt: new Date(Date.now() + 60_000),
    });
    screenshotIds.push(analysis.screenshotId);
    return analysis;
  }

  beforeAll(async () => {
    const moduleFixture = await Test.createTestingModule({
      imports: [AppModule],
    }).compile();
    app = moduleFixture.createNestApplication();
    await app.init();
    repository = app.get(AnalysisRepository);
    prisma = app.get(PrismaService);
  });

  afterAll(async () => {
    await prisma.screenshot.deleteMany({
      where: { id: { in: screenshotIds } },
    });
    await app.close();
  });

  it('refuses a second analysis over identical screenshot bytes', async () => {
    const sha256 = randomUUID();
    await createVocabularyAnalysis({ sha256 });

    await expect(createVocabularyAnalysis({ sha256 })).rejects.toThrow();
  });

  // The invariant that rules out a parallel VocabularyAnalysis table: with two
  // tables, @unique is per table and one key could exist in both at once.
  it('keeps the idempotency key unique across both kinds', async () => {
    const idempotencyKey = randomUUID();
    await createVocabularyAnalysis({ idempotencyKey });

    await expect(
      createVocabularyAnalysis({
        idempotencyKey,
        kind: AnalysisKind.CALENDAR,
      }),
    ).rejects.toThrow();
  });

  it('flips retention from transient to permanent when an item is created', async () => {
    const analysis = await createVocabularyAnalysis({});
    expect(analysis.screenshot.purgeAt).not.toBeNull();

    await repository.finalizeVocabulary({
      analysisId: analysis.id,
      term: 'skepticism',
      definition: 'An attitude of doubting whether something is true.',
      partOfSpeech: 'noun',
      pronunciation: null,
      example: null,
      sourceSentence: draft.sourceSentence,
    });

    const confirmed = await repository.findAnalysis(analysis.id);
    expect(confirmed?.status).toBe(AnalysisStatus.CONFIRMED);
    expect(confirmed?.screenshot.purgeAt).toBeNull();
    expect(confirmed?.vocabularyItem?.term).toBe('skepticism');
  });

  it('returns the existing item rather than inserting a second one', async () => {
    const analysis = await createVocabularyAnalysis({});
    const first = await repository.finalizeVocabulary({
      analysisId: analysis.id,
      term: 'skepticism',
      definition: 'First definition.',
      partOfSpeech: null,
      pronunciation: null,
      example: null,
      sourceSentence: null,
    });
    const second = await repository.finalizeVocabulary({
      analysisId: analysis.id,
      term: 'something else',
      definition: 'Second definition.',
      partOfSpeech: null,
      pronunciation: null,
      example: null,
      sourceSentence: null,
    });

    expect(second.id).toBe(first.id);
    expect(second.definition).toBe('First definition.');
  });

  it('cascades the analysis and item away with the screenshot row', async () => {
    const analysis = await createVocabularyAnalysis({});
    await repository.finalizeVocabulary({
      analysisId: analysis.id,
      term: 'skepticism',
      definition: 'An attitude of doubting whether something is true.',
      partOfSpeech: null,
      pronunciation: null,
      example: null,
      sourceSentence: null,
    });

    await prisma.screenshot.delete({ where: { id: analysis.screenshotId } });

    await expect(repository.findAnalysis(analysis.id)).resolves.toBeNull();
    await expect(
      prisma.vocabularyItem.findUnique({ where: { analysisId: analysis.id } }),
    ).resolves.toBeNull();
  });
});
