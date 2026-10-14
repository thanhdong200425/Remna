import {
  Injectable,
  Logger,
  type OnApplicationBootstrap,
  type OnApplicationShutdown,
} from '@nestjs/common';
import { PlayApiUnavailableError } from './play-developer-api';
import { PlaySubscriptionService } from './play-subscription.service';

const CHECK_INTERVAL_MS = 60 * 60 * 1_000;
const CHECKS_PER_RUN = 100;

/**
 * Reads again every purchase that is past its end time. A Google notification
 * does this already; this job is for a notification that never arrived, so a
 * plan that ended still goes back to free.
 */
@Injectable()
export class PlayRecheckService
  implements OnApplicationBootstrap, OnApplicationShutdown
{
  private readonly logger = new Logger(PlayRecheckService.name);
  private timer?: NodeJS.Timeout;

  constructor(private readonly subscriptions: PlaySubscriptionService) {}

  onApplicationBootstrap(): void {
    void this.check();
    this.timer = setInterval(() => void this.check(), CHECK_INTERVAL_MS);
    this.timer.unref();
  }

  onApplicationShutdown(): void {
    if (this.timer) clearInterval(this.timer);
  }

  /** Public for the test. Returns the number of purchases it read again. */
  async check(now = new Date()): Promise<number> {
    let checked = 0;
    try {
      const tokens = await this.subscriptions.dueForCheck(now, CHECKS_PER_RUN);
      for (const token of tokens) {
        await this.subscriptions.refresh(token, now);
        checked += 1;
      }
    } catch (error) {
      // Google is not configured or not reachable. The next run tries again.
      if (!(error instanceof PlayApiUnavailableError)) {
        this.logger.warn('Play purchase check failed');
      }
    }
    if (checked > 0) this.logger.log(`Checked ${checked} Play purchases`);
    return checked;
  }
}
