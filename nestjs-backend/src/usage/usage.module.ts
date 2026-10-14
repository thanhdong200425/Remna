import { Module } from '@nestjs/common';
import { AuthModule } from '../auth/auth.module';
import { DevPlanController } from './dev-plan.controller';
import { ScanUsageService } from './scan-usage.service';
import { UsageController } from './usage.controller';
import { UsageRepository } from './usage.repository';

@Module({
  // AuthModule: the controllers use AccessTokenGuard.
  imports: [AuthModule],
  controllers: [UsageController, DevPlanController],
  providers: [ScanUsageService, UsageRepository],
  exports: [ScanUsageService],
})
export class UsageModule {}
