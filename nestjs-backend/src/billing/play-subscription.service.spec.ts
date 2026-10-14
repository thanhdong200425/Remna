import { HttpStatus } from '@nestjs/common';
import type { ConfigService } from '@nestjs/config';
import { PlaySubscriptionState } from '../generated/prisma/client';
import type { ScanUsageService } from '../usage/scan-usage.service';
import {
  PlayApiUnavailableError,
  type PlayPurchase,
} from './play-developer-api';
import type {
  PlaySubscriptionRecord,
  PlaySubscriptionRepository,
} from './play-subscription.repository';
import {
  isEntitled,
  PlaySubscriptionService,
} from './play-subscription.service';

const userId = '0b8c6f0e-2c1d-4b8e-9d5e-1f2a3b4c5d6e';
const otherUserId = '7f1c2c1e-2f0b-4c59-9a55-0f6f5f3f6a01';
const now = new Date('2026-10-15T09:00:00.000Z');
const later = new Date('2026-11-15T09:00:00.000Z');
const earlier = new Date('2026-10-01T09:00:00.000Z');

function purchase(overrides: Partial<PlayPurchase> = {}): PlayPurchase {
  return {
    state: PlaySubscriptionState.ACTIVE,
    productId: 'remnas_pro',
    basePlanId: 'yearly',
    expiresAt: later,
    autoRenewing: true,
    acknowledged: false,
    accountId: userId,
    linkedPurchaseToken: null,
    ...overrides,
  };
}

function row(
  overrides: Partial<PlaySubscriptionRecord> = {},
): PlaySubscriptionRecord {
  return {
    id: 'row-1',
    userId,
    purchaseToken: 'token-1',
    productId: 'remnas_pro',
    basePlanId: 'yearly',
    state: PlaySubscriptionState.ACTIVE,
    expiresAt: later,
    autoRenewing: true,
    acknowledged: true,
    checkedAt: now,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

describe('isEntitled', () => {
  it.each([
    [PlaySubscriptionState.ACTIVE, later, true],
    [PlaySubscriptionState.IN_GRACE_PERIOD, later, true],
    // "Will not renew": paid until the end time.
    [PlaySubscriptionState.CANCELED, later, true],
    [PlaySubscriptionState.CANCELED, earlier, false],
    [PlaySubscriptionState.CANCELED, null, false],
    [PlaySubscriptionState.PENDING, null, false],
    [PlaySubscriptionState.ON_HOLD, earlier, false],
    [PlaySubscriptionState.PAUSED, earlier, false],
    [PlaySubscriptionState.EXPIRED, earlier, false],
  ])('%s that ends at %s gives a paid plan: %s', (state, expiresAt, paid) => {
    expect(isEntitled({ state, expiresAt }, now)).toBe(paid);
  });
});

describe(PlaySubscriptionService.name, () => {
  const repository = {
    findByToken: jest.fn(),
    findByUser: jest.fn(),
    userExists: jest.fn(),
    store: jest.fn(),
    markAcknowledged: jest.fn(),
    expire: jest.fn(),
    dueForCheck: jest.fn(),
  };
  const api = { getSubscription: jest.fn(), acknowledge: jest.fn() };
  const usage = { setPlan: jest.fn() };
  const config = { getOrThrow: () => 'remnas_pro' };
  const service = new PlaySubscriptionService(
    repository as unknown as PlaySubscriptionRepository,
    api,
    usage as unknown as ScanUsageService,
    config as unknown as ConfigService,
  );

  function register(token = 'token-1') {
    return service.register(userId, { purchaseToken: token }, now);
  }

  beforeEach(() => {
    jest.resetAllMocks();
    api.getSubscription.mockResolvedValue(purchase());
    repository.findByToken.mockResolvedValue(null);
    repository.findByUser.mockResolvedValue([row()]);
  });

  it('stores a new purchase, acknowledges it after the store, and makes the user Pro', async () => {
    const order: string[] = [];
    repository.store.mockImplementation(() => order.push('store'));
    api.acknowledge.mockImplementation(() => order.push('acknowledge'));

    await expect(register()).resolves.toEqual({ plan: 'pro' });

    expect(repository.store).toHaveBeenCalledWith(
      userId,
      'token-1',
      purchase(),
      now,
    );
    expect(order).toEqual(['store', 'acknowledge']);
    expect(repository.markAcknowledged).toHaveBeenCalledWith('token-1');
    expect(usage.setPlan).toHaveBeenCalledWith(userId, 'pro');
  });

  // The app sends the token again after a lost answer, and on every restore.
  it('gives the same answer for a token it knows, with no second acknowledge', async () => {
    api.getSubscription.mockResolvedValue(purchase({ acknowledged: true }));
    repository.findByToken.mockResolvedValue(row());

    await expect(register()).resolves.toEqual({ plan: 'pro' });

    expect(api.acknowledge).not.toHaveBeenCalled();
  });

  it.each([
    ['a token Google does not know', null],
    ['a purchase of another product', purchase({ productId: 'other' })],
  ])(
    'answers INVALID_PURCHASE for %s, and stores nothing',
    async (_name, answer) => {
      api.getSubscription.mockResolvedValue(answer);

      await expect(register()).rejects.toMatchObject({
        status: HttpStatus.BAD_REQUEST,
        response: { code: 'INVALID_PURCHASE' },
      });
      expect(repository.store).not.toHaveBeenCalled();
    },
  );

  it.each([undefined, {}, { purchaseToken: '' }, { purchaseToken: 5 }])(
    'answers INVALID_PURCHASE for the body %p, with no call to Google',
    async (body) => {
      await expect(service.register(userId, body, now)).rejects.toMatchObject({
        response: { code: 'INVALID_PURCHASE' },
      });
      expect(api.getSubscription).not.toHaveBeenCalled();
    },
  );

  it.each([
    [
      'Google names another account',
      purchase({ accountId: otherUserId }),
      null,
    ],
    [
      'the token is stored for another user',
      purchase({ accountId: null }),
      row({ userId: otherUserId }),
    ],
  ])(
    'answers PURCHASE_OF_ANOTHER_ACCOUNT when %s',
    async (_name, answer, stored) => {
      api.getSubscription.mockResolvedValue(answer);
      repository.findByToken.mockResolvedValue(stored);

      await expect(register()).rejects.toMatchObject({
        status: HttpStatus.CONFLICT,
        response: { code: 'PURCHASE_OF_ANOTHER_ACCOUNT' },
      });
      expect(repository.store).not.toHaveBeenCalled();
      expect(usage.setPlan).not.toHaveBeenCalled();
    },
  );

  it('stores a pending purchase, answers PURCHASE_PENDING, and does not acknowledge it', async () => {
    api.getSubscription.mockResolvedValue(
      purchase({ state: PlaySubscriptionState.PENDING, expiresAt: null }),
    );
    repository.findByUser.mockResolvedValue([
      row({ state: PlaySubscriptionState.PENDING, expiresAt: null }),
    ]);

    await expect(register()).rejects.toMatchObject({
      status: HttpStatus.CONFLICT,
      response: { code: 'PURCHASE_PENDING' },
    });
    expect(repository.store).toHaveBeenCalled();
    expect(api.acknowledge).not.toHaveBeenCalled();
    expect(usage.setPlan).toHaveBeenCalledWith(userId, 'free');
  });

  // A plan change gives a new token. The old one must not keep a plan alive.
  it('expires the token that the new purchase replaces, and the user stays Pro', async () => {
    api.getSubscription.mockResolvedValue(
      purchase({ linkedPurchaseToken: 'token-0' }),
    );

    await expect(register()).resolves.toEqual({ plan: 'pro' });

    expect(repository.expire).toHaveBeenCalledWith('token-0', now);
  });

  it('answers BILLING_UNAVAILABLE when Google cannot be asked, and keeps the plan', async () => {
    api.getSubscription.mockRejectedValue(
      new PlayApiUnavailableError('Google Play is not configured'),
    );

    await expect(register()).rejects.toMatchObject({
      status: HttpStatus.SERVICE_UNAVAILABLE,
      response: { code: 'BILLING_UNAVAILABLE' },
    });
    expect(usage.setPlan).not.toHaveBeenCalled();
  });

  it('keeps the purchase when the acknowledge fails, so a later check can do it', async () => {
    api.acknowledge.mockRejectedValue(new PlayApiUnavailableError('down'));

    await expect(register()).resolves.toEqual({ plan: 'pro' });

    expect(repository.markAcknowledged).not.toHaveBeenCalled();
  });

  describe('refresh', () => {
    it('sets the plan to free when Google says the purchase expired', async () => {
      api.getSubscription.mockResolvedValue(
        purchase({ state: PlaySubscriptionState.EXPIRED, acknowledged: true }),
      );
      repository.findByToken.mockResolvedValue(row());
      repository.findByUser.mockResolvedValue([
        row({ state: PlaySubscriptionState.EXPIRED }),
      ]);

      await service.refresh('token-1', now);

      expect(usage.setPlan).toHaveBeenCalledWith(userId, 'free');
    });

    it('finds the user of a new token from the account id the app gave to Google', async () => {
      repository.userExists.mockResolvedValue(true);

      await service.refresh('token-1', now);

      expect(repository.userExists).toHaveBeenCalledWith(userId);
      expect(repository.store).toHaveBeenCalledWith(
        userId,
        'token-1',
        expect.anything(),
        now,
      );
    });

    it.each([
      ['no account id', null, false],
      ['an account id that is not a user id', 'abc', false],
      ['a user that was deleted', userId, false],
    ])('skips a new token with %s', async (_name, accountId, exists) => {
      api.getSubscription.mockResolvedValue(purchase({ accountId }));
      repository.userExists.mockResolvedValue(exists);

      await service.refresh('token-1', now);

      expect(repository.store).not.toHaveBeenCalled();
    });

    it('expires a stored token that Google no longer knows', async () => {
      api.getSubscription.mockResolvedValue(null);
      repository.findByToken.mockResolvedValue(row());
      repository.findByUser.mockResolvedValue([
        row({ state: PlaySubscriptionState.EXPIRED }),
      ]);

      await service.refresh('token-1', now);

      expect(repository.expire).toHaveBeenCalledWith('token-1', now);
      expect(usage.setPlan).toHaveBeenCalledWith(userId, 'free');
    });

    // The caller tries again later: the notification is sent again, the job runs again.
    it('throws when Google cannot be asked', async () => {
      api.getSubscription.mockRejectedValue(
        new PlayApiUnavailableError('down'),
      );

      await expect(service.refresh('token-1', now)).rejects.toBeInstanceOf(
        PlayApiUnavailableError,
      );
    });
  });
});
