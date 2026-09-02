import { Module } from '@nestjs/common';
import { CalendarAnalysisController } from './calendar-analysis.controller';
import { CalendarAnalysisService } from './calendar-analysis.service';
import { LangChainCalendarAgent } from './calendar-agent.service';
import { CalendarCleanupService } from './calendar-cleanup.service';
import { CalendarDraftService } from './calendar-draft.service';
import { CalendarItemController } from './calendar-item.controller';
import { CalendarRepository } from './calendar.repository';
import { ImageStorageService } from './image-storage.service';
import { ImageValidatorService } from './image-validator.service';
import { LocalProductApiGuard } from './local-product-api.guard';

@Module({
  controllers: [CalendarAnalysisController, CalendarItemController],
  providers: [
    CalendarAnalysisService,
    CalendarCleanupService,
    CalendarDraftService,
    CalendarRepository,
    ImageStorageService,
    ImageValidatorService,
    LangChainCalendarAgent,
    LocalProductApiGuard,
  ],
})
export class CalendarModule {}
