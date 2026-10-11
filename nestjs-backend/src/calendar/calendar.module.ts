import { Module } from '@nestjs/common';
import { AnalysisCoreModule } from '../analysis/analysis-core.module';
import { CalendarDraftService } from './calendar-draft.service';
import { CalendarHandler } from './calendar.handler';

@Module({
  imports: [AnalysisCoreModule],
  providers: [CalendarDraftService, CalendarHandler],
  exports: [CalendarDraftService, CalendarHandler],
})
export class CalendarModule {}
