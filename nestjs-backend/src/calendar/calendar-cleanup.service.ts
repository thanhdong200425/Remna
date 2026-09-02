import {
  Injectable,
  Logger,
  type OnApplicationBootstrap,
  type OnApplicationShutdown,
} from '@nestjs/common';
import { CalendarAnalysisService } from './calendar-analysis.service';

const CLEANUP_INTERVAL_MS = 60 * 60 * 1_000;

@Injectable()
export class CalendarCleanupService
  implements OnApplicationBootstrap, OnApplicationShutdown
{
  private readonly logger = new Logger(CalendarCleanupService.name);
  private timer?: NodeJS.Timeout;

  constructor(private readonly analysisService: CalendarAnalysisService) {}

  onApplicationBootstrap(): void {
    void this.cleanup();
    this.timer = setInterval(() => void this.cleanup(), CLEANUP_INTERVAL_MS);
    this.timer.unref();
  }

  onApplicationShutdown(): void {
    if (this.timer) clearInterval(this.timer);
  }

  private async cleanup(): Promise<void> {
    try {
      const count = await this.analysisService.purgeExpiredDrafts();
      if (count > 0) this.logger.log(`Purged ${count} expired calendar drafts`);
    } catch {
      this.logger.warn('Calendar draft cleanup failed');
    }
  }
}
