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

const payload = {
  term: 'skepticism',
  definition: 'An attitude of doubting whether something is true.',
  partOfSpeech: 'noun',
  pronunciation: null,
  example: null,
  sourceSentence: draft.sourceSentence,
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

    await repository.finalizeItem({
      analysisId: analysis.id,
      kind: AnalysisKind.VOCABULARY,
      payload,
      externalId: null,
    });

    const confirmed = await repository.findAnalysis(analysis.id);
    expect(confirmed?.status).toBe(AnalysisStatus.CONFIRMED);
    expect(confirmed?.screenshot.purgeAt).toBeNull();
    expect(confirmed?.item?.kind).toBe(AnalysisKind.VOCABULARY);
    expect(confirmed?.item?.payload).toEqual(payload);
  });

  it('returns the existing item rather than inserting a second one', async () => {
    const analysis = await createVocabularyAnalysis({});
    const first = await repository.finalizeItem({
      analysisId: analysis.id,
      kind: AnalysisKind.VOCABULARY,
      payload: { ...payload, definition: 'First definition.' },
      externalId: null,
    });
    const second = await repository.finalizeItem({
      analysisId: analysis.id,
      kind: AnalysisKind.VOCABULARY,
      payload: { ...payload, definition: 'Second definition.' },
      externalId: null,
    });

    expect(second.id).toBe(first.id);
    expect(second.payload).toMatchObject({ definition: 'First definition.' });
  });

  // The rule `CalendarItem.androidEventId @unique` enforced before the generic
  // table: one Android event belongs to one item.
  it('refuses a second calendar item for the same Android event', async () => {
    const externalId = randomUUID();
    const first = await createVocabularyAnalysis({
      kind: AnalysisKind.CALENDAR,
    });
    const second = await createVocabularyAnalysis({
      kind: AnalysisKind.CALENDAR,
    });
    await repository.finalizeItem({
      analysisId: first.id,
      kind: AnalysisKind.CALENDAR,
      payload,
      externalId,
    });

    await expect(
      repository.finalizeItem({
        analysisId: second.id,
        kind: AnalysisKind.CALENDAR,
        payload,
        externalId,
      }),
    ).rejects.toThrow();
  });

  // PostgreSQL treats every NULL as distinct in a unique index, which is what
  // lets kinds with nothing in another app share the `externalId` column.
  it('allows many items with no external id', async () => {
    const first = await createVocabularyAnalysis({});
    const second = await createVocabularyAnalysis({});

    for (const analysis of [first, second]) {
      await repository.finalizeItem({
        analysisId: analysis.id,
        kind: AnalysisKind.VOCABULARY,
        payload,
        externalId: null,
      });
    }

    await expect(
      prisma.item.count({
        where: { analysisId: { in: [first.id, second.id] } },
      }),
    ).resolves.toBe(2);
  });

  it('lists items of every kind together, newest first', async () => {
    const older = await createVocabularyAnalysis({});
    const newer = await createVocabularyAnalysis({
      kind: AnalysisKind.CALENDAR,
    });
    const word = await repository.finalizeItem({
      analysisId: older.id,
      kind: AnalysisKind.VOCABULARY,
      payload,
      externalId: null,
    });
    const event = await repository.finalizeItem({
      analysisId: newer.id,
      kind: AnalysisKind.CALENDAR,
      payload,
      externalId: randomUUID(),
    });

    const ids = (await repository.listItems()).map((item) => item.id);

    expect(ids).toContain(word.id);
    expect(ids.indexOf(event.id)).toBeLessThan(ids.indexOf(word.id));
  });

  it('cascades the analysis and item away with the screenshot row', async () => {
    const analysis = await createVocabularyAnalysis({});
    await repository.finalizeItem({
      analysisId: analysis.id,
      kind: AnalysisKind.VOCABULARY,
      payload,
      externalId: null,
    });

    await prisma.screenshot.delete({ where: { id: analysis.screenshotId } });

    await expect(repository.findAnalysis(analysis.id)).resolves.toBeNull();
    await expect(
      prisma.item.findUnique({ where: { analysisId: analysis.id } }),
    ).resolves.toBeNull();
  });
});
