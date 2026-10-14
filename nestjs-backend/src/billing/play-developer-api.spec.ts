import { PlaySubscriptionState } from '../generated/prisma/client';
import { toPlayPurchase } from './play-developer-api';

describe('toPlayPurchase', () => {
  it('reads the fields Remnas uses from a SubscriptionPurchaseV2', () => {
    expect(
      toPlayPurchase({
        subscriptionState: 'SUBSCRIPTION_STATE_ACTIVE',
        acknowledgementState: 'ACKNOWLEDGEMENT_STATE_PENDING',
        linkedPurchaseToken: 'token-0',
        externalAccountIdentifiers: { obfuscatedExternalAccountId: 'user-1' },
        lineItems: [
          {
            productId: 'remnas_pro',
            expiryTime: '2027-10-15T09:00:00.000Z',
            autoRenewingPlan: { autoRenewEnabled: true },
            offerDetails: { basePlanId: 'yearly' },
          },
        ],
      }),
    ).toEqual({
      state: PlaySubscriptionState.ACTIVE,
      productId: 'remnas_pro',
      basePlanId: 'yearly',
      expiresAt: new Date('2027-10-15T09:00:00.000Z'),
      autoRenewing: true,
      acknowledged: false,
      accountId: 'user-1',
      linkedPurchaseToken: 'token-0',
    });
  });

  it.each([
    [
      'SUBSCRIPTION_STATE_PENDING_PURCHASE_CANCELED',
      PlaySubscriptionState.EXPIRED,
    ],
    [
      'SUBSCRIPTION_STATE_IN_GRACE_PERIOD',
      PlaySubscriptionState.IN_GRACE_PERIOD,
    ],
    // A state added by Google later gives no paid plan.
    ['SUBSCRIPTION_STATE_SOMETHING_NEW', PlaySubscriptionState.EXPIRED],
  ])('maps %s to %s', (state, stored) => {
    expect(
      toPlayPurchase({
        subscriptionState: state,
        lineItems: [{ productId: 'remnas_pro' }],
      }),
    ).toMatchObject({ state: stored, expiresAt: null, accountId: null });
  });

  it('answers null for an answer with no line item', () => {
    expect(
      toPlayPurchase({ subscriptionState: 'SUBSCRIPTION_STATE_ACTIVE' }),
    ).toBeNull();
  });
});
