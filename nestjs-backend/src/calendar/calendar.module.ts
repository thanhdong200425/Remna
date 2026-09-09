import { Module } from '@nestjs/common';
import { AnalysisCoreModule } from '../analysis/analysis-core.module';
import { CalendarDraftService } from './calendar-draft.service';
import { CalendarItemController } from './calendar-item.controller';
import { CalendarItemService } from './calendar-item.service';

@Module({
  imports: [AnalysisCoreModule],
  controllers: [CalendarItemController],
  providers: [CalendarDraftService, CalendarItemService],
  exports: [CalendarDraftService, CalendarItemService],
})
export class CalendarModule {}
