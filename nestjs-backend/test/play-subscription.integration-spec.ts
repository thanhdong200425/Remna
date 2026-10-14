import { randomUUID } from 'node:crypto';
import { ConfigModule } from '@nestjs/config';
import { Test } from '@nestjs/testing';
import {
  PlayDeveloperApi,
  type PlayPurchase,
} from '../src/billing/play-developer-api';
import { PlaySubscriptionRepository } from '../src/billing/play-subscription.repository';
import { PlaySubscriptionService } from '../src/billing/play-subscription.service';
import { ScanUsageService } from '../src/usage/scan-usage.service';
import { UsageRepository } from '../src/usage/usage.repository';
import { validateEnvironment } from '../src/config/environment';
import { PlaySubscriptionState } from '../src/generated/prisma/client';
import { PrismaModule } from '../src/prisma/prisma.module';
import { PrismaService } from '../src/prisma/prisma.service';

const now = new Date('2026-10-15T09:00:00.000Z');

const purchase = {
  state: PlaySubscriptionState.ACTIVE,
  productId: 'remnas_pro',
  basePlanId: 'yearly',
  expiresAt: new Date('2026-11-15T09:00:00.000Z'),
  autoRenewing: true,
  acknowledged: false,
  accountId: null,
  linkedPurchaseToken: null,
};

/** The SQL of the purchase rows against PostgreSQL. */
describe('Play subscriptions (integration)', () => {
  let prisma: PrismaService;
  let repository: PlaySubscriptionRepository;
  let service: PlaySubscriptionService;
  let usage: ScanUsageService;
  /** What the fake Google answers, by token. */
  const google = new Map<string, PlayPurchase>();
  const userIds: string[] = [];

  async function createUser(): Promise<string> {
    const user = await prisma.user.create({
      data: { email: `${randomUUID()}@play.test`, emailVerifiedAt: new Date() },
    });
    userIds.push(user.id);
    return user.id;
  }

  beforeAll(async () => {
    const moduleFixture = await Test.createTestingModule({
      imports: [
        ConfigModule.forRoot({ isGlobal: true, validate: validateEnvironment }),
        PrismaModule,
      ],
      providers: [
        PlaySubscriptionRepository,
        PlaySubscriptionService,
        ScanUsageService,
        UsageRepository,
        {
          provide: PlayDeveloperApi,
          useValue: {
            getSubscription: (token: string) =>
              Promise.resolve(google.get(token) ?? null),
            acknowledge: () => Promise.resolve(),
          },
        },
      ],
    }).compile();
    prisma = moduleFixture.get(PrismaService);
    repository = moduleFixture.get(PlaySubscriptionRepository);
    service = moduleFixture.get(PlaySubscriptionService);
    usage = moduleFixture.get(ScanUsageService);
  });

  afterAll(async () => {
    await prisma.user.deleteMany({ where: { id: { in: userIds } } });
    await prisma.$disconnect();
  });

  it('stores one row for a token that two requests store at the same moment', async () => {
    const user = await createUser();
    const token = randomUUID();

    await Promise.all([
      repository.store(user, token, purchase, now),
      repository.store(user, token, purchase, now),
      repository.store(user, token, purchase, now),
    ]);

    await expect(
      prisma.playSubscription.count({ where: { purchaseToken: token } }),
    ).resolves.toBe(1);
  });

  it('keeps the first user of a token on a later store', async () => {
    const user = await createUser();
    const other = await createUser();
    const token = randomUUID();

    await repository.store(user, token, purchase, now);
    await repository.store(
      other,
      token,
      { ...purchase, autoRenewing: false },
      now,
    );

    await expect(repository.findByToken(token)).resolves.toMatchObject({
      userId: user,
      autoRenewing: false,
    });
  });

  it('lists for a new check only rows past their end time that are not expired', async () => {
    const user = await createUser();
    const past = randomUUID();
    const future = randomUUID();
    const gone = randomUUID();
    const ended = new Date('2026-10-01T09:00:00.000Z');
    await repository.store(user, past, { ...purchase, expiresAt: ended }, now);
    await repository.store(user, future, purchase, now);
    await repository.store(
      user,
      gone,
      { ...purchase, state: PlaySubscriptionState.EXPIRED, expiresAt: ended },
      now,
    );

    const due = await repository.dueForCheck(now, 1_000);

    expect(due).toContain(past);
    expect(due).not.toContain(future);
    expect(due).not.toContain(gone);
  });

  it('makes a user Pro with a purchase, and free again when it expires', async () => {
    const user = await createUser();
    const token = randomUUID();
    google.set(token, { ...purchase, accountId: user });

    await expect(
      service.register(user, { purchaseToken: token }, now),
    ).resolves.toEqual({ plan: 'pro' });
    await expect(usage.usageOf(user, now)).resolves.toMatchObject({
      plan: 'pro',
      limit: 30,
    });
    await expect(repository.findByToken(token)).resolves.toMatchObject({
      acknowledged: true,
    });

    google.set(token, {
      ...purchase,
      accountId: user,
      state: PlaySubscriptionState.EXPIRED,
      acknowledged: true,
    });
    await service.refresh(token, now);

    await expect(usage.usageOf(user, now)).resolves.toMatchObject({
      plan: 'free',
      limit: 3,
    });
  });

  it('refuses a token that another account registered first', async () => {
    const user = await createUser();
    const other = await createUser();
    const token = randomUUID();
    google.set(token, { ...purchase, accountId: null });
    await service.register(user, { purchaseToken: token }, now);

    await expect(
      service.register(other, { purchaseToken: token }, now),
    ).rejects.toMatchObject({
      response: { code: 'PURCHASE_OF_ANOTHER_ACCOUNT' },
    });
    await expect(usage.usageOf(other, now)).resolves.toMatchObject({
      plan: 'free',
    });
  });

  // What `DELETE /me` relies on.
  it('deletes the purchase rows of a user with the user', async () => {
    const user = await createUser();
    await repository.store(user, randomUUID(), purchase, now);

    await prisma.user.delete({ where: { id: user } });

    await expect(
      prisma.playSubscription.count({ where: { userId: user } }),
    ).resolves.toBe(0);
  });
});
