import { PlayApiUnavailableError } from './play-developer-api';
import { PlayRecheckService } from './play-recheck.service';
import type { PlaySubscriptionService } from './play-subscription.service';

describe(PlayRecheckService.name, () => {
  const subscriptions = { dueForCheck: jest.fn(), refresh: jest.fn() };
  const service = new PlayRecheckService(
    subscriptions as unknown as PlaySubscriptionService,
  );
  const now = new Date('2026-10-15T09:00:00.000Z');

  beforeEach(() => jest.resetAllMocks());

  it('reads again every purchase that is past its end time', async () => {
    subscriptions.dueForCheck.mockResolvedValue(['token-1', 'token-2']);

    await expect(service.check(now)).resolves.toBe(2);

    expect(subscriptions.dueForCheck).toHaveBeenCalledWith(now, 100);
    expect(subscriptions.refresh).toHaveBeenCalledWith('token-1', now);
    expect(subscriptions.refresh).toHaveBeenCalledWith('token-2', now);
  });

  it('stops for this run when Google cannot be asked', async () => {
    subscriptions.dueForCheck.mockResolvedValue(['token-1', 'token-2']);
    subscriptions.refresh.mockRejectedValue(
      new PlayApiUnavailableError('down'),
    );

    await expect(service.check(now)).resolves.toBe(0);

    expect(subscriptions.refresh).toHaveBeenCalledTimes(1);
  });
});
