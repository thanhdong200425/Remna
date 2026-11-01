import { Module } from '@nestjs/common';
import { AuthModule } from '../auth/auth.module';
import {
  RateLimiterFactory,
  RedisRateLimiterFactory,
} from '../auth/auth-rate-limiter.service';
import { DevPlanController } from './dev-plan.controller';
import { ScanUsageService } from './scan-usage.service';
import { UsageController } from './usage.controller';
import { UsageRepository } from './usage.repository';
import { WordLookupUsageService } from './word-lookup-usage.service';

@Module({
  // AuthModule: the controllers use AccessTokenGuard.
  imports: [AuthModule],
  controllers: [UsageController, DevPlanController],
  providers: [
    ScanUsageService,
    UsageRepository,
    WordLookupUsageService,
    { provide: RateLimiterFactory, useClass: RedisRateLimiterFactory },
  ],
  exports: [ScanUsageService, WordLookupUsageService],
})
export class UsageModule {}
