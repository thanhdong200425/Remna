import {
  Injectable,
  Logger,
  type OnApplicationBootstrap,
  type OnApplicationShutdown,
} from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { PubSub, type Message, type Subscription } from '@google-cloud/pubsub';
import { z } from 'zod';
import { PlaySubscriptionService } from './play-subscription.service';

/**
 * A real-time developer notification of Google Play. Only the fields this
 * code reads. The kind of event (`notificationType`) is not one of them:
 * the service reads the current state of the purchase from Google.
 */
const notificationSchema = z.object({
  packageName: z.string().optional(),
  subscriptionNotification: z
    .object({ purchaseToken: z.string().min(1) })
    .optional(),
  voidedPurchaseNotification: z
    .object({ purchaseToken: z.string().min(1) })
    .optional(),
});

/**
 * Pulls the notifications of Google Play from Pub/Sub: renewals, cancels,
 * refunds, payment problems.
 *
 * It runs only with `GOOGLE_PLAY_PUBSUB_SUBSCRIPTION`. A pull needs no public
 * URL, so it works the same on every server.
 */
@Injectable()
export class PlayNotificationsService
  implements OnApplicationBootstrap, OnApplicationShutdown
{
  private readonly logger = new Logger(PlayNotificationsService.name);
  private readonly subscriptionName?: string;
  private readonly keyFile?: string;
  private readonly packageName?: string;
  private subscription?: Subscription;

  constructor(
    private readonly subscriptions: PlaySubscriptionService,
    config: ConfigService,
  ) {
    this.subscriptionName = config.get<string>(
      'GOOGLE_PLAY_PUBSUB_SUBSCRIPTION',
    );
    this.keyFile = config.get<string>('GOOGLE_PLAY_SERVICE_ACCOUNT_FILE');
    this.packageName = config.get<string>('GOOGLE_PLAY_PACKAGE_NAME');
  }

  onApplicationBootstrap(): void {
    if (!this.subscriptionName || !this.keyFile) return;
    this.subscription = new PubSub({ keyFilename: this.keyFile }).subscription(
      this.subscriptionName,
      // One at a time: two messages of one purchase must not run together.
      { flowControl: { maxMessages: 1 } },
    );
    this.subscription.on('message', (message: Message) => {
      void this.onMessage(message);
    });
    this.subscription.on('error', () => {
      this.logger.warn('Pub/Sub subscription failed');
    });
    this.logger.log('Listening for Google Play notifications');
  }

  async onApplicationShutdown(): Promise<void> {
    await this.subscription?.close();
  }

  private async onMessage(message: Message): Promise<void> {
    if (await this.handle(message.data)) message.ack();
    else message.nack();
  }

  /**
   * Returns true when the message is done and Google can forget it. False
   * makes Google send it again later. Public for the test.
   */
  async handle(data: Buffer): Promise<boolean> {
    let json: unknown;
    try {
      json = JSON.parse(data.toString('utf8'));
    } catch {
      return true;
    }
    const notification = notificationSchema.safeParse(json);
    // A test notification of the Play Console, or a kind this code does not use.
    if (!notification.success) return true;
    if (notification.data.packageName !== this.packageName) return true;

    const token =
      notification.data.subscriptionNotification?.purchaseToken ??
      notification.data.voidedPurchaseNotification?.purchaseToken;
    if (!token) return true;

    try {
      await this.subscriptions.refresh(token);
      return true;
    } catch {
      this.logger.warn('Could not handle a Google Play notification');
      return false;
    }
  }
}
