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
  /** Owns every row a test creates, unless the test names `other`. */
  let owner: string;
  let other: string;
  const userIds: string[] = [];

  async function createUser(): Promise<string> {
    const user = await prisma.user.create({
      data: {
        email: `${randomUUID()}@ownership.test`,
        emailVerifiedAt: new Date(),
      },
    });
    userIds.push(user.id);
    return user.id;
  }

  async function createVocabularyAnalysis(overrides: {
    userId?: string;
    sha256?: string;
    idempotencyKey?: string;
    kind?: AnalysisKind;
    storageKey?: string;
  }) {
    return repository.createAnalysis({
      userId: overrides.userId ?? owner,
      image: image(overrides.sha256 ?? randomUUID()),
      storageKey: overrides.storageKey ?? `${randomUUID()}.png`,
      accessTokenHash: randomUUID(),
      idempotencyKey: overrides.idempotencyKey ?? randomUUID(),
      kind: overrides.kind ?? AnalysisKind.VOCABULARY,
      model: 'gemini-3.5-flash-lite',
      attemptCount: 1,
      draft,
      expiresAt: new Date(Date.now() + 60_000),
    });
  }

  function finalizeWord(analysisId: string) {
    return repository.finalizeItem({
      analysisId,
      kind: AnalysisKind.VOCABULARY,
      payload,
      externalId: null,
    });
  }

  beforeAll(async () => {
    const moduleFixture = await Test.createTestingModule({
      imports: [AppModule],
    }).compile();
    app = moduleFixture.createNestApplication();
    await app.init();
    repository = app.get(AnalysisRepository);
    prisma = app.get(PrismaService);
    owner = await createUser();
    other = await createUser();
  });

  // Every product row goes with its user (ON DELETE CASCADE).
  afterAll(async () => {
    await prisma.user.deleteMany({ where: { id: { in: userIds } } });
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

    const confirmed = await repository.findAnalysis(owner, analysis.id);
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

    const ids = (await repository.listItems(owner)).map((item) => item.id);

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

    await expect(
      repository.findAnalysis(owner, analysis.id),
    ).resolves.toBeNull();
    await expect(
      prisma.item.findUnique({ where: { analysisId: analysis.id } }),
    ).resolves.toBeNull();
  });
  describe('ownership', () => {
    // Before `userId`, the second user got the first user's analysis back as
    // a duplicate, and with it the first user's item.
    it('lets two users analyze the same image and finds only their own', async () => {
      const sha256 = randomUUID();
      const mine = await createVocabularyAnalysis({ sha256 });
      const theirs = await createVocabularyAnalysis({ userId: other, sha256 });

      expect(theirs.id).not.toBe(mine.id);
      await expect(
        repository.findDuplicate(owner, randomUUID(), sha256),
      ).resolves.toMatchObject({ id: mine.id });
      await expect(
        repository.findDuplicate(other, randomUUID(), sha256),
      ).resolves.toMatchObject({ id: theirs.id });
    });

    it('lets two users send the same idempotency key', async () => {
      const idempotencyKey = randomUUID();
      const mine = await createVocabularyAnalysis({ idempotencyKey });
      const theirs = await createVocabularyAnalysis({
        userId: other,
        idempotencyKey,
      });

      await expect(
        repository.findDuplicate(other, idempotencyKey, randomUUID()),
      ).resolves.toMatchObject({ id: theirs.id });
      expect(theirs.id).not.toBe(mine.id);
    });

    it('finds no duplicate for a user who never sent this image or key', async () => {
      const sha256 = randomUUID();
      const idempotencyKey = randomUUID();
      await createVocabularyAnalysis({ sha256, idempotencyKey });

      await expect(
        repository.findDuplicate(other, idempotencyKey, sha256),
      ).resolves.toBeNull();
    });

    // The Android event id comes from one phone. Two users can have the same.
    it('lets two users save an item with the same external id', async () => {
      const externalId = randomUUID();
      const mine = await createVocabularyAnalysis({
        kind: AnalysisKind.CALENDAR,
      });
      const theirs = await createVocabularyAnalysis({
        userId: other,
        kind: AnalysisKind.CALENDAR,
      });

      for (const analysis of [mine, theirs]) {
        await repository.finalizeItem({
          analysisId: analysis.id,
          kind: AnalysisKind.CALENDAR,
          payload,
          externalId,
        });
      }

      await expect(prisma.item.count({ where: { externalId } })).resolves.toBe(
        2,
      );
    });

    it('gives a new item the owner of its analysis', async () => {
      const analysis = await createVocabularyAnalysis({ userId: other });

      const item = await finalizeWord(analysis.id);

      expect(item.userId).toBe(other);
    });

    it('does not read or delete a draft of another user', async () => {
      const analysis = await createVocabularyAnalysis({});

      await expect(
        repository.findAnalysis(other, analysis.id),
      ).resolves.toBeNull();
      await expect(
        repository.deleteDraft(other, analysis.id),
      ).resolves.toBeNull();

      await expect(
        repository.findAnalysis(owner, analysis.id),
      ).resolves.toMatchObject({ id: analysis.id });
    });

    it('does not read, list or delete an item of another user', async () => {
      const analysis = await createVocabularyAnalysis({});
      const item = await finalizeWord(analysis.id);

      await expect(repository.findItem(other, item.id)).resolves.toBeNull();
      await expect(repository.deleteItem(other, item.id)).resolves.toBeNull();
      const theirIds = (await repository.listItems(other)).map((row) => row.id);
      expect(theirIds).not.toContain(item.id);

      await expect(repository.findItem(owner, item.id)).resolves.toMatchObject({
        id: item.id,
      });
    });

    it('deletes an item for its owner and returns the file to remove', async () => {
      const storageKey = `${randomUUID()}.png`;
      const analysis = await createVocabularyAnalysis({ storageKey });
      const item = await finalizeWord(analysis.id);

      await expect(repository.deleteItem(owner, item.id)).resolves.toBe(
        storageKey,
      );
      await expect(repository.findItem(owner, item.id)).resolves.toBeNull();
    });

    it('lists the screenshot files of one user only', async () => {
      const user = await createUser();
      const draftKey = `${randomUUID()}.png`;
      const itemKey = `${randomUUID()}.png`;
      await createVocabularyAnalysis({ userId: user, storageKey: draftKey });
      const confirmed = await createVocabularyAnalysis({
        userId: user,
        storageKey: itemKey,
      });
      await finalizeWord(confirmed.id);
      await createVocabularyAnalysis({ userId: other });

      const keys = await repository.screenshotKeysOf(user);

      expect(keys.sort()).toEqual([draftKey, itemKey].sort());
    });

    // What `DELETE /me` relies on for the rows.
    it('deletes every product row of a user with the user', async () => {
      const user = await createUser();
      const draftOnly = await createVocabularyAnalysis({ userId: user });
      const confirmed = await createVocabularyAnalysis({ userId: user });
      await finalizeWord(confirmed.id);
      const kept = await createVocabularyAnalysis({ userId: other });

      await prisma.user.delete({ where: { id: user } });

      await expect(
        prisma.screenshot.count({ where: { userId: user } }),
      ).resolves.toBe(0);
      await expect(
        prisma.analysis.count({
          where: { id: { in: [draftOnly.id, confirmed.id] } },
        }),
      ).resolves.toBe(0);
      await expect(
        prisma.item.count({ where: { userId: user } }),
      ).resolves.toBe(0);
      await expect(
        repository.findAnalysis(other, kept.id),
      ).resolves.toMatchObject({ id: kept.id });
    });

    it('refuses a product row for a user that does not exist', async () => {
      await expect(
        createVocabularyAnalysis({ userId: randomUUID() }),
      ).rejects.toThrow();
    });
  });
});
