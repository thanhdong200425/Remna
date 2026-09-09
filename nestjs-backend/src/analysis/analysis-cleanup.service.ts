import {
  Injectable,
  Logger,
  type OnApplicationBootstrap,
  type OnApplicationShutdown,
} from '@nestjs/common';
import { AnalysisService } from './analysis.service';

const CLEANUP_INTERVAL_MS = 60 * 60 * 1_000;

@Injectable()
export class AnalysisCleanupService
  implements OnApplicationBootstrap, OnApplicationShutdown
{
  private readonly logger = new Logger(AnalysisCleanupService.name);
  private timer?: NodeJS.Timeout;

  constructor(private readonly analysisService: AnalysisService) {}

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
      if (count > 0) this.logger.log(`Purged ${count} expired analysis drafts`);
    } catch {
      this.logger.warn('Analysis draft cleanup failed');
    }
  }
}
