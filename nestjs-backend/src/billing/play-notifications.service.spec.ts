import type { ConfigService } from '@nestjs/config';
import { PlayNotificationsService } from './play-notifications.service';
import type { PlaySubscriptionService } from './play-subscription.service';

describe(PlayNotificationsService.name, () => {
  const subscriptions = { refresh: jest.fn() };
  const settings: Record<string, string> = {
    GOOGLE_PLAY_PACKAGE_NAME: 'com.dong.remnas',
  };
  const service = new PlayNotificationsService(
    subscriptions as unknown as PlaySubscriptionService,
    { get: (key: string) => settings[key] } as unknown as ConfigService,
  );

  function data(body: unknown): Buffer {
    return Buffer.from(JSON.stringify(body));
  }

  beforeEach(() => jest.resetAllMocks());

  it('reads the purchase of a subscription notification again, then is done', async () => {
    await expect(
      service.handle(
        data({
          packageName: 'com.dong.remnas',
          subscriptionNotification: {
            notificationType: 2,
            purchaseToken: 'token-1',
          },
        }),
      ),
    ).resolves.toBe(true);

    expect(subscriptions.refresh).toHaveBeenCalledWith('token-1');
  });

  it('reads the purchase of a refund again', async () => {
    await service.handle(
      data({
        packageName: 'com.dong.remnas',
        voidedPurchaseNotification: { purchaseToken: 'token-1' },
      }),
    );

    expect(subscriptions.refresh).toHaveBeenCalledWith('token-1');
  });

  it('asks Google to send the message again when the refresh fails', async () => {
    subscriptions.refresh.mockRejectedValue(new Error('down'));

    await expect(
      service.handle(
        data({
          packageName: 'com.dong.remnas',
          subscriptionNotification: { purchaseToken: 'token-1' },
        }),
      ),
    ).resolves.toBe(false);
  });

  it.each([
    [
      'a test notification of the Play Console',
      data({
        packageName: 'com.dong.remnas',
        testNotification: { version: '1.0' },
      }),
    ],
    [
      'a message of another app',
      data({
        packageName: 'com.other',
        subscriptionNotification: { purchaseToken: 'token-1' },
      }),
    ],
    ['a message that is not JSON', Buffer.from('not json')],
  ])('is done with %s, with no refresh', async (_name, message) => {
    await expect(service.handle(message)).resolves.toBe(true);
    expect(subscriptions.refresh).not.toHaveBeenCalled();
  });
});
