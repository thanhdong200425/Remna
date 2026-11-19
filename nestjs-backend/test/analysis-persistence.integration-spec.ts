import { randomUUID } from 'node:crypto';
import { Test } from '@nestjs/testing';
import type { INestApplication } from '@nestjs/common';
import { AppModule } from '../src/app.module';
import type { LangChainAnalysisAgent } from '../src/analysis/analysis-agent.service';
import { AnalysisRepository } from '../src/analysis/analysis.repository';
import { AnalysisService } from '../src/analysis/analysis.service';
import type { AgentExtraction } from '../src/analysis/analysis.schemas';
import type { ImageStorageService } from '../src/analysis/image-storage.service';
import type { ValidatedImage } from '../src/analysis/image-validator.service';
import { KindSwitchService } from '../src/analysis/kind-switch.service';
import { AnalysisKind, AnalysisStatus } from '../src/generated/prisma/client';
import { KindRegistry } from '../src/items/kind-registry';
import { ScanUsageService } from '../src/usage/scan-usage.service';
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
      detectedKinds: [overrides.kind ?? AnalysisKind.VOCABULARY],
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

  describe('finalize and draft deletion at the same time', () => {
    function gate() {
      let resolve!: () => void;
      const promise = new Promise<void>((done) => {
        resolve = done;
      });
      return { promise, resolve: () => resolve() };
    }

    async function waitForGate(promise: Promise<void>): Promise<void> {
      let timer: ReturnType<typeof setTimeout> | undefined;
      try {
        await Promise.race([
          promise,
          new Promise<never>((_, reject) => {
            timer = setTimeout(
              () => reject(new Error('The transaction did not reach the gate')),
              2_000,
            );
          }),
        ]);
      } finally {
        if (timer) clearTimeout(timer);
      }
    }

    // Observe PostgreSQL, rather than assume a request is blocked after a sleep.
    async function waitForScreenshotLock(): Promise<void> {
      const deadline = Date.now() + 2_000;
      while (Date.now() < deadline) {
        const [row] = await prisma.$queryRaw<{ count: number }[]>`
          SELECT count(*)::int AS count
          FROM pg_stat_activity
          WHERE datname = current_database()
            AND wait_event_type = 'Lock'
            AND query LIKE '%FOR UPDATE OF s%'
        `;
        if (row.count > 0) return;
        await new Promise<void>((resolve) => setTimeout(resolve, 10));
      }
      throw new Error(
        'The second request did not wait for the screenshot lock',
      );
    }

    it('keeps the item and screenshot when finalize takes the lock first', async () => {
      const analysis = await createVocabularyAnalysis({});
      const entered = gate();
      const release = gate();
      const held = prisma.$extends({
        query: {
          item: {
            async create({ args, query }) {
              entered.resolve();
              await release.promise;
              return query(args);
            },
          },
        },
      });
      const saving = new AnalysisRepository(
        held as unknown as PrismaService,
      ).finalizeItem({
        analysisId: analysis.id,
        kind: AnalysisKind.VOCABULARY,
        payload,
        externalId: null,
      });
      const saved = Promise.allSettled([saving]);
      let deleting: Promise<string | null> | undefined;
      try {
        await waitForGate(entered.promise);
        deleting = repository.deleteDraft(owner, analysis.id);
        const results = Promise.allSettled([saving, deleting]);
        await waitForScreenshotLock();
        release.resolve();
        await results;

        const item = await saving;
        await expect(deleting).resolves.toBeNull();
        await expect(
          repository.findAnalysis(owner, analysis.id),
        ).resolves.toMatchObject({
          status: AnalysisStatus.CONFIRMED,
          item: { id: item.id },
          screenshot: { id: analysis.screenshotId },
        });
      } finally {
        release.resolve();
        await saved;
        if (deleting) await Promise.allSettled([deleting]);
      }
    });

    it('answers ANALYSIS_NOT_FOUND when deletion takes the lock first', async () => {
      const analysis = await createVocabularyAnalysis({});
      const entered = gate();
      const release = gate();
      const held = prisma.$extends({
        query: {
          screenshot: {
            async delete({ args, query }) {
              entered.resolve();
              await release.promise;
              return query(args);
            },
          },
        },
      });
      const deleting = new AnalysisRepository(
        held as unknown as PrismaService,
      ).deleteDraft(owner, analysis.id);
      const deleted = Promise.allSettled([deleting]);
      let saving: Promise<unknown> | undefined;
      try {
        await waitForGate(entered.promise);
        saving = app.get(AnalysisService).finalize(owner, analysis.id, payload);
        const results = Promise.allSettled([deleting, saving]);
        await waitForScreenshotLock();
        release.resolve();
        await results;

        await expect(deleting).resolves.toBe(analysis.screenshot.storageKey);
        await expect(saving).rejects.toMatchObject({
          status: 404,
          response: { code: 'ANALYSIS_NOT_FOUND' },
        });
        await expect(
          repository.findAnalysis(owner, analysis.id),
        ).resolves.toBeNull();
        await expect(
          prisma.item.count({ where: { analysisId: analysis.id } }),
        ).resolves.toBe(0);
        await expect(
          prisma.screenshot.count({ where: { id: analysis.screenshotId } }),
        ).resolves.toBe(0);
      } finally {
        release.resolve();
        await deleted;
        if (saving) await Promise.allSettled([saving]);
      }
    });

    it('returns one item to two concurrent finalizations', async () => {
      const analysis = await createVocabularyAnalysis({});

      const [first, second] = await Promise.all([
        finalizeWord(analysis.id),
        finalizeWord(analysis.id),
      ]);

      expect(second.id).toBe(first.id);
      await expect(
        prisma.item.count({ where: { analysisId: analysis.id } }),
      ).resolves.toBe(1);
    });

    it('returns the file key only once to two concurrent deletions', async () => {
      const analysis = await createVocabularyAnalysis({});

      const results = await Promise.all([
        repository.deleteDraft(owner, analysis.id),
        repository.deleteDraft(owner, analysis.id),
      ]);

      expect(results).toContain(null);
      expect(results.filter((key) => key !== null)).toEqual([
        analysis.screenshot.storageKey,
      ]);
    });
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

  // Step 3 added two enum values. These tests run against the real database,
  // so they also show that the migration is applied and that the handlers of
  // the two kinds are in the handler list of the real app.
  describe('place and contact items', () => {
    // Invented values. The phone number is not real, and the domain is example.com.
    const lumen = {
      name: 'Cafe Lumen',
      address: '12 Hang Bac, Hanoi',
      note: null,
    };
    const anna = {
      name: 'Anna Tran',
      company: 'Northwind Studio',
      jobTitle: null,
      phones: ['+84 90 555 0101'],
      emails: ['anna@example.com'],
    };

    async function finalize(kind: AnalysisKind, body: unknown) {
      const analysis = await createVocabularyAnalysis({ kind });
      const handler = app.get(KindRegistry).forKind(kind);
      const item = await repository.finalizeItem({
        analysisId: analysis.id,
        kind,
        ...handler.buildItem(analysis, body),
      });
      return { handler, item };
    }

    it('stores and reads a place item', async () => {
      const { handler, item } = await finalize(AnalysisKind.PLACE, lumen);

      const stored = await repository.findItem(owner, item.id);

      expect(stored?.kind).toBe(AnalysisKind.PLACE);
      expect(stored?.externalId).toBeNull();
      expect(stored && handler.itemFields(stored)).toEqual(lumen);
    });

    it('stores and reads a contact item', async () => {
      const { handler, item } = await finalize(AnalysisKind.CONTACT, anna);

      const stored = await repository.findItem(owner, item.id);

      expect(stored?.kind).toBe(AnalysisKind.CONTACT);
      expect(stored?.externalId).toBeNull();
      expect(stored && handler.itemFields(stored)).toEqual(anna);
    });

    // The unique key is (user, kind, externalId), and a place has no external
    // id. PostgreSQL counts each NULL as a value of its own, so the second
    // place of a user is not refused.
    it('stores two places of one user with no external id', async () => {
      const first = await finalize(AnalysisKind.PLACE, lumen);
      const second = await finalize(AnalysisKind.PLACE, {
        ...lumen,
        name: 'Giang Cafe',
      });

      const ids = (await repository.listItems(owner)).map((item) => item.id);

      expect(ids).toContain(first.item.id);
      expect(ids).toContain(second.item.id);
    });

    it('does not show a place to another user', async () => {
      const { item } = await finalize(AnalysisKind.PLACE, lumen);

      await expect(repository.findItem(other, item.id)).resolves.toBeNull();
    });
  });

  // Step 4 added two enum values, with the same reason for these tests.
  describe('task and reminder items', () => {
    const timeZone = 'Asia/Ho_Chi_Minh';
    const report = {
      title: 'Send the report',
      dueDate: '2026-10-16',
      dueTime: null,
      note: null,
    };
    const callMom = {
      title: 'Call mom',
      date: '2026-10-12',
      time: '18:00',
      note: null,
    };

    // The handler reads the time zone from the draft of the analysis.
    async function finalize(
      kind: AnalysisKind,
      body: Record<string, string | null>,
    ) {
      const analysis = await createVocabularyAnalysis({ kind });
      const handler = app.get(KindRegistry).forKind(kind);
      const item = await repository.finalizeItem({
        analysisId: analysis.id,
        kind,
        ...handler.buildItem(
          { ...analysis, draft: { candidates: [body], timeZone } },
          body,
        ),
      });
      return { handler, item };
    }

    it('stores and reads a task, then links its calendar event', async () => {
      const { handler, item } = await finalize(AnalysisKind.TASK, report);

      await expect(
        repository.linkExternalId({
          userId: owner,
          id: item.id,
          kind: AnalysisKind.TASK,
          externalId: '4021',
        }),
      ).resolves.toBe('linked');
      const stored = await repository.findItem(owner, item.id);

      expect(stored?.kind).toBe(AnalysisKind.TASK);
      expect(stored && handler.itemFields(stored)).toEqual({
        ...report,
        timeZone,
        calendarEventId: '4021',
      });
    });

    it('stores and reads a reminder with no calendar event', async () => {
      const { handler, item } = await finalize(AnalysisKind.REMINDER, callMom);

      const stored = await repository.findItem(owner, item.id);

      expect(stored?.kind).toBe(AnalysisKind.REMINDER);
      expect(stored && handler.itemFields(stored)).toEqual({
        ...callMom,
        timeZone,
        calendarEventId: null,
      });
    });
  });

  // Step 5 added one enum value, with the same reason for these tests.
  describe('note items', () => {
    // Invented values. The domain is example.com.
    const oats = {
      title: 'Overnight oats',
      text: '½ cup oats\n½ cup milk 😀',
      links: ['https://example.com/overnight-oats'],
    };

    async function finalize(body: unknown) {
      const analysis = await createVocabularyAnalysis({
        kind: AnalysisKind.NOTE,
      });
      const handler = app.get(KindRegistry).forKind(AnalysisKind.NOTE);
      const item = await repository.finalizeItem({
        analysisId: analysis.id,
        kind: AnalysisKind.NOTE,
        ...handler.buildItem(analysis, body),
      });
      return { handler, item };
    }

    // The text keeps its line break and its emoji through the JSON column.
    it('stores and reads a note item', async () => {
      const { handler, item } = await finalize(oats);

      const stored = await repository.findItem(owner, item.id);

      expect(stored?.kind).toBe(AnalysisKind.NOTE);
      expect(stored?.externalId).toBeNull();
      expect(stored && handler.itemFields(stored)).toEqual(oats);
    });

    it('stores a link with no scheme as an https link', async () => {
      const { handler, item } = await finalize({
        title: null,
        text: null,
        links: ['example.com/a'],
      });

      const stored = await repository.findItem(owner, item.id);

      expect(stored && handler.itemFields(stored)).toEqual({
        title: null,
        text: null,
        links: ['https://example.com/a'],
      });
    });

    it('does not show a note to another user', async () => {
      const { item } = await finalize(oats);

      await expect(repository.findItem(other, item.id)).resolves.toBeNull();
    });
  });

  describe('kind switch', () => {
    const eventDraft = { title: 'Team planning' };

    function switchToEvent(analysisId: string, userId = owner) {
      return repository.switchKind({
        userId,
        id: analysisId,
        fromKind: AnalysisKind.VOCABULARY,
        kind: AnalysisKind.CALENDAR,
        draft: eventDraft,
        otherDrafts: { vocabulary: draft },
      });
    }

    it('stores the kinds the agent saw with a new analysis', async () => {
      const analysis = await repository.createAnalysis({
        userId: owner,
        image: image(randomUUID()),
        storageKey: `${randomUUID()}.png`,
        accessTokenHash: randomUUID(),
        idempotencyKey: randomUUID(),
        kind: AnalysisKind.VOCABULARY,
        detectedKinds: [AnalysisKind.VOCABULARY, AnalysisKind.CALENDAR],
        model: 'gemini-3.5-flash-lite',
        attemptCount: 1,
        draft,
        expiresAt: new Date(Date.now() + 60_000),
      });

      expect(analysis).toMatchObject({
        detectedKinds: [AnalysisKind.VOCABULARY, AnalysisKind.CALENDAR],
        otherDrafts: {},
      });
    });

    it('changes the kind and the draft, and keeps the old draft', async () => {
      const analysis = await createVocabularyAnalysis({});

      await expect(switchToEvent(analysis.id)).resolves.toMatchObject({
        id: analysis.id,
        kind: AnalysisKind.CALENDAR,
        draft: eventDraft,
        otherDrafts: { vocabulary: draft },
        // The first choice of the agent stays in the list.
        detectedKinds: [AnalysisKind.VOCABULARY],
      });
    });

    it('removes a reservation, so the draft can be reserved again', async () => {
      const analysis = await createVocabularyAnalysis({});
      await prisma.analysis.update({
        where: { id: analysis.id },
        data: { status: AnalysisStatus.RESERVED, reservedDraft: eventDraft },
      });

      await expect(switchToEvent(analysis.id)).resolves.toMatchObject({
        status: AnalysisStatus.DRAFT,
        reservedDraft: null,
      });
    });

    it('writes nothing when the draft is on another kind already', async () => {
      const analysis = await createVocabularyAnalysis({});
      await switchToEvent(analysis.id);

      // The same request again: the row is no longer on `fromKind`.
      await expect(switchToEvent(analysis.id)).resolves.toBeNull();
    });

    it('writes nothing for a confirmed analysis', async () => {
      const analysis = await createVocabularyAnalysis({});
      await finalizeWord(analysis.id);

      await expect(switchToEvent(analysis.id)).resolves.toBeNull();
      await expect(
        repository.findAnalysis(owner, analysis.id),
      ).resolves.toMatchObject({ kind: AnalysisKind.VOCABULARY, draft });
    });

    it('writes nothing for a draft of another user', async () => {
      const analysis = await createVocabularyAnalysis({});

      await expect(switchToEvent(analysis.id, other)).resolves.toBeNull();
      await repository.rememberMissingKind(other, analysis.id, {
        calendar: null,
      });

      await expect(
        repository.findAnalysis(owner, analysis.id),
      ).resolves.toMatchObject({
        kind: AnalysisKind.VOCABULARY,
        otherDrafts: {},
      });
    });

    it('remembers a kind with no result', async () => {
      const analysis = await createVocabularyAnalysis({});

      await repository.rememberMissingKind(owner, analysis.id, {
        calendar: null,
      });

      await expect(
        repository.findAnalysis(owner, analysis.id),
      ).resolves.toMatchObject({
        kind: AnalysisKind.VOCABULARY,
        otherDrafts: { calendar: null },
      });
    });
  });

  describe('external id link', () => {
    function link(id: string, externalId: string, userId = owner) {
      return repository.linkExternalId({
        userId,
        id,
        kind: AnalysisKind.VOCABULARY,
        externalId,
      });
    }

    async function savedWord(userId = owner) {
      const analysis = await createVocabularyAnalysis({ userId });
      return finalizeWord(analysis.id);
    }

    it('links an external id to an item of its owner', async () => {
      const item = await savedWord();
      const noteId = randomUUID();

      await expect(link(item.id, noteId)).resolves.toBe('linked');

      await expect(repository.findItem(owner, item.id)).resolves.toMatchObject({
        externalId: noteId,
      });
    });

    // The app sends the link again after a lost answer.
    it('links the same id twice', async () => {
      const item = await savedWord();
      const noteId = randomUUID();
      await link(item.id, noteId);

      await expect(link(item.id, noteId)).resolves.toBe('linked');
    });

    it('replaces an old id', async () => {
      const item = await savedWord();
      await link(item.id, randomUUID());
      const newer = randomUUID();

      await expect(link(item.id, newer)).resolves.toBe('linked');

      await expect(repository.findItem(owner, item.id)).resolves.toMatchObject({
        externalId: newer,
      });
    });

    it('does not link an item of another user', async () => {
      const item = await savedWord();

      await expect(link(item.id, randomUUID(), other)).resolves.toBe('missing');

      await expect(repository.findItem(owner, item.id)).resolves.toMatchObject({
        externalId: null,
      });
    });

    // The route of one kind must never change the id of another kind.
    it('does not link an item of another kind', async () => {
      const item = await savedWord();

      await expect(
        repository.linkExternalId({
          userId: owner,
          id: item.id,
          kind: AnalysisKind.CALENDAR,
          externalId: randomUUID(),
        }),
      ).resolves.toBe('missing');
    });

    it('reports taken when another item of the user has the id', async () => {
      const first = await savedWord();
      const second = await savedWord();
      const noteId = randomUUID();
      await link(first.id, noteId);

      await expect(link(second.id, noteId)).resolves.toBe('taken');

      await expect(
        repository.findItem(owner, second.id),
      ).resolves.toMatchObject({ externalId: null });
    });

    // An Anki note id comes from one phone. Two users can have the same number.
    it('lets two users link the same id', async () => {
      const mine = await savedWord();
      const theirs = await savedWord(other);
      const noteId = randomUUID();
      await link(mine.id, noteId);

      await expect(link(theirs.id, noteId, other)).resolves.toBe('linked');
    });
  });

  // Each kind costs at most one agent call per screenshot, also when requests
  // arrive at the same moment. The lock is one conditional UPDATE, so only a
  // real database can show that it lets exactly one request pass.
  describe('kind switch lock', () => {
    const minute = 60_000;

    function lock(analysisId: string, userId = owner, now = new Date()) {
      return repository.lockKindSwitch(
        userId,
        analysisId,
        now,
        new Date(now.getTime() + 3 * minute),
      );
    }

    it('gives the lock to one of two requests', async () => {
      const analysis = await createVocabularyAnalysis({});

      const results = await Promise.all([
        lock(analysis.id),
        lock(analysis.id),
        lock(analysis.id),
      ]);

      expect(results.filter((until) => until !== null)).toHaveLength(1);
    });

    it('gives the lock back, so the next request can take it', async () => {
      const analysis = await createVocabularyAnalysis({});
      const until = await lock(analysis.id);
      await expect(lock(analysis.id)).resolves.toBeNull();

      await repository.unlockKindSwitch(owner, analysis.id, until!);

      await expect(lock(analysis.id)).resolves.not.toBeNull();
    });

    // A server that stopped during the agent call never gives its lock back.
    it('gives a lock that ended to the next request', async () => {
      const analysis = await createVocabularyAnalysis({});
      const longAgo = new Date(Date.now() - 10 * minute);
      await lock(analysis.id, owner, longAgo);

      await expect(lock(analysis.id)).resolves.not.toBeNull();
    });

    // The first request ran past the end of its lock, and a second one took it.
    it('leaves the lock of another request when it unlocks', async () => {
      const analysis = await createVocabularyAnalysis({});
      const longAgo = new Date(Date.now() - 10 * minute);
      const first = await lock(analysis.id, owner, longAgo);
      await lock(analysis.id);

      await repository.unlockKindSwitch(owner, analysis.id, first!);

      await expect(lock(analysis.id)).resolves.toBeNull();
    });

    it('refuses a draft of another user, and a confirmed analysis', async () => {
      const analysis = await createVocabularyAnalysis({});
      await expect(lock(analysis.id, other)).resolves.toBeNull();
      // The refused request of the other user took nothing.
      const until = await lock(analysis.id);
      expect(until).not.toBeNull();
      await repository.unlockKindSwitch(other, analysis.id, until!);
      await expect(lock(analysis.id)).resolves.toBeNull();

      const confirmed = await createVocabularyAnalysis({});
      await finalizeWord(confirmed.id);
      await expect(lock(confirmed.id)).resolves.toBeNull();
    });

    it('runs the agent once for switches at the same moment', async () => {
      const analysis = await createVocabularyAnalysis({});
      const context = {
        now: '2026-09-01T12:00:00+07:00',
        timeZone: 'Asia/Ho_Chi_Minh',
        locale: 'en-VN',
        language: 'en' as const,
      };
      const extraction = {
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
      // The agent answers only when the test lets it, so every request below
      // is in flight at the same time.
      let answer: () => void = () => undefined;
      const waiting = new Promise<void>((resolve) => (answer = resolve));
      const agent = {
        analyzeAs: jest.fn(async () => {
          await waiting;
          return { extraction, attemptCount: 1 };
        }),
      };
      const storage = { read: jest.fn().mockResolvedValue(Buffer.from('img')) };
      const kinds = app.get(KindRegistry);
      const service = new KindSwitchService(
        repository,
        storage as unknown as ImageStorageService,
        kinds,
        app.get(ScanUsageService),
        agent as unknown as LangChainAnalysisAgent,
      );
      const target = kinds.forKind(AnalysisKind.CALENDAR);
      const record = (await repository.findAnalysis(owner, analysis.id))!;

      const requests = Array.from({ length: 5 }, () =>
        service.switchTo(record, target, context).then(
          (switched) => switched.kind,
          (error: { response?: { code?: string } }) => error.response?.code,
        ),
      );
      // Four requests are refused while the first one still waits for the agent.
      const refused = await Promise.all(
        requests.map((request) =>
          Promise.race([request, new Promise((done) => setTimeout(done, 500))]),
        ),
      );
      expect(
        refused.filter((code) => code === 'KIND_SWITCH_IN_PROGRESS'),
      ).toHaveLength(4);

      answer();
      const results = await Promise.all(requests);

      expect(agent.analyzeAs).toHaveBeenCalledTimes(1);
      expect(
        results.filter((result) => result === AnalysisKind.CALENDAR),
      ).toHaveLength(1);
      // The lock is free again, and the same request now needs no agent call.
      const after = (await repository.findAnalysis(owner, analysis.id))!;
      expect(after).toMatchObject({
        kind: AnalysisKind.CALENDAR,
        switchLockedUntil: null,
      });
      await expect(service.switchTo(after, target, context)).resolves.toBe(
        after,
      );
      expect(agent.analyzeAs).toHaveBeenCalledTimes(1);
    });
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
