import { Module } from '@nestjs/common';
import { CalendarModule } from '../calendar/calendar.module';
import { VocabularyModule } from '../vocabulary/vocabulary.module';
import { AnalysisCoreModule } from './analysis-core.module';
import { AnalysisCleanupService } from './analysis-cleanup.service';
import { AnalysisController } from './analysis.controller';
import { AnalysisService } from './analysis.service';

@Module({
  imports: [AnalysisCoreModule, CalendarModule, VocabularyModule],
  controllers: [AnalysisController],
  providers: [AnalysisService, AnalysisCleanupService],
})
export class AnalysisModule {}
