import { Module } from '@nestjs/common';
import { AuthModule } from '../auth/auth.module';
import { CalendarModule } from '../calendar/calendar.module';
import { ItemsModule } from '../items/items.module';
import { UsageModule } from '../usage/usage.module';
import { VocabularyModule } from '../vocabulary/vocabulary.module';
import { AnalysisCoreModule } from './analysis-core.module';
import { AnalysisCleanupService } from './analysis-cleanup.service';
import { AnalysisController } from './analysis.controller';
import { AnalysisService } from './analysis.service';
import { KindSwitchService } from './kind-switch.service';

@Module({
  // AuthModule: the controller uses AccessTokenGuard.
  imports: [
    AuthModule,
    AnalysisCoreModule,
    CalendarModule,
    VocabularyModule,
    ItemsModule,
    UsageModule,
  ],
  controllers: [AnalysisController],
  providers: [AnalysisService, AnalysisCleanupService, KindSwitchService],
})
export class AnalysisModule {}
