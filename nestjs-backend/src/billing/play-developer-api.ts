import { Injectable } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { GoogleAuth } from 'google-auth-library';
import { PlaySubscriptionState } from '../generated/prisma/client';

/** One subscription purchase, as the Google Play Developer API answers it. */
export type PlayPurchase = {
  state: PlaySubscriptionState;
  productId: string;
  basePlanId: string;
  /** Null while the purchase is pending. */
  expiresAt: Date | null;
  autoRenewing: boolean;
  acknowledged: boolean;
  /** `obfuscatedExternalAccountId`: the app sets it to the Remnas user id. */
  accountId: string | null;
  /** The token this purchase replaces, after a plan change or a new start. */
  linkedPurchaseToken: string | null;
};

/** Google cannot be asked: no service account is set, or the call failed. */
export class PlayApiUnavailableError extends Error {
  constructor(message: string) {
    super(message);
    this.name = 'PlayApiUnavailableError';
  }
}

/**
 * The two calls Remnas makes to the Google Play Developer API. An abstract
 * class like `EmailSender`, so a test binds a fake and never calls Google.
 */
export abstract class PlayDeveloperApi {
  /**
   * Null when Google does not know the token for this app. Throws
   * `PlayApiUnavailableError` when Google cannot be asked.
   */
  abstract getSubscription(purchaseToken: string): Promise<PlayPurchase | null>;

  /** Idempotent at Google: a second call for the same token changes nothing. */
  abstract acknowledge(productId: string, purchaseToken: string): Promise<void>;
}

const API = 'https://androidpublisher.googleapis.com/androidpublisher/v3';
const SCOPE = 'https://www.googleapis.com/auth/androidpublisher';

/** `subscriptionState` of `purchases.subscriptionsv2`, to the stored enum. */
const STATES: Record<string, PlaySubscriptionState> = {
  SUBSCRIPTION_STATE_PENDING: PlaySubscriptionState.PENDING,
  SUBSCRIPTION_STATE_ACTIVE: PlaySubscriptionState.ACTIVE,
  SUBSCRIPTION_STATE_IN_GRACE_PERIOD: PlaySubscriptionState.IN_GRACE_PERIOD,
  SUBSCRIPTION_STATE_ON_HOLD: PlaySubscriptionState.ON_HOLD,
  SUBSCRIPTION_STATE_PAUSED: PlaySubscriptionState.PAUSED,
  SUBSCRIPTION_STATE_CANCELED: PlaySubscriptionState.CANCELED,
  SUBSCRIPTION_STATE_EXPIRED: PlaySubscriptionState.EXPIRED,
  // The user cancelled a pending purchase before it was paid.
  SUBSCRIPTION_STATE_PENDING_PURCHASE_CANCELED: PlaySubscriptionState.EXPIRED,
};

/** The fields Remnas reads from `SubscriptionPurchaseV2`. */
type SubscriptionPurchaseV2 = {
  subscriptionState?: string;
  acknowledgementState?: string;
  linkedPurchaseToken?: string;
  externalAccountIdentifiers?: { obfuscatedExternalAccountId?: string };
  lineItems?: {
    productId?: string;
    expiryTime?: string;
    autoRenewingPlan?: { autoRenewEnabled?: boolean };
    offerDetails?: { basePlanId?: string };
  }[];
};

/** Exported for the unit test. An answer with no line item is not a purchase. */
export function toPlayPurchase(
  body: SubscriptionPurchaseV2,
): PlayPurchase | null {
  const item = body.lineItems?.[0];
  if (!item?.productId) return null;
  const expiresAt = item.expiryTime ? new Date(item.expiryTime) : null;
  return {
    // A state this code does not know gives no paid plan.
    state:
      STATES[body.subscriptionState ?? ''] ?? PlaySubscriptionState.EXPIRED,
    productId: item.productId,
    basePlanId: item.offerDetails?.basePlanId ?? '',
    expiresAt:
      expiresAt && !Number.isNaN(expiresAt.getTime()) ? expiresAt : null,
    autoRenewing: item.autoRenewingPlan?.autoRenewEnabled === true,
    acknowledged:
      body.acknowledgementState === 'ACKNOWLEDGEMENT_STATE_ACKNOWLEDGED',
    accountId:
      body.externalAccountIdentifiers?.obfuscatedExternalAccountId ?? null,
    linkedPurchaseToken: body.linkedPurchaseToken ?? null,
  };
}

/**
 * Calls Google with the service account in `GOOGLE_PLAY_SERVICE_ACCOUNT_FILE`.
 * Without that file and `GOOGLE_PLAY_PACKAGE_NAME`, every call throws
 * `PlayApiUnavailableError`, so local development needs no Google key.
 */
@Injectable()
export class GooglePlayDeveloperApi extends PlayDeveloperApi {
  private readonly packageName?: string;
  private readonly auth?: GoogleAuth;

  constructor(config: ConfigService) {
    super();
    this.packageName = config.get<string>('GOOGLE_PLAY_PACKAGE_NAME');
    const keyFile = config.get<string>('GOOGLE_PLAY_SERVICE_ACCOUNT_FILE');
    if (keyFile) this.auth = new GoogleAuth({ keyFile, scopes: [SCOPE] });
  }

  async getSubscription(purchaseToken: string): Promise<PlayPurchase | null> {
    const body = await this.call<SubscriptionPurchaseV2>(
      'GET',
      `purchases/subscriptionsv2/tokens/${encodeURIComponent(purchaseToken)}`,
    );
    return body ? toPlayPurchase(body) : null;
  }

  async acknowledge(productId: string, purchaseToken: string): Promise<void> {
    await this.call(
      'POST',
      `purchases/subscriptions/${encodeURIComponent(productId)}/tokens/${encodeURIComponent(purchaseToken)}:acknowledge`,
    );
  }

  /** Null for a token Google does not know (400, 404, 410). */
  private async call<T>(
    method: 'GET' | 'POST',
    path: string,
  ): Promise<T | null> {
    if (!this.auth || !this.packageName) {
      throw new PlayApiUnavailableError('Google Play is not configured');
    }
    try {
      const response = await this.auth.request<T>({
        method,
        url: `${API}/applications/${encodeURIComponent(this.packageName)}/${path}`,
        timeout: 15_000,
      });
      return response.data;
    } catch (error) {
      const status = (error as { response?: { status?: number } }).response
        ?.status;
      if (status === 400 || status === 404 || status === 410) return null;
      // Not the error itself: its message can hold the purchase token.
      throw new PlayApiUnavailableError(
        `Google Play answered ${status ?? 'nothing'}`,
      );
    }
  }
}
