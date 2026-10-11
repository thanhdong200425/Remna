import { Module } from '@nestjs/common';
import { AnalysisCoreModule } from '../analysis/analysis-core.module';
import { KIND_HANDLERS, type KindHandler } from '../analysis/kind-handler';
import { AuthModule } from '../auth/auth.module';
import { CalendarHandler } from '../calendar/calendar.handler';
import { CalendarModule } from '../calendar/calendar.module';
import { VocabularyHandler } from '../vocabulary/vocabulary.handler';
import { VocabularyModule } from '../vocabulary/vocabulary.module';
import { ItemController } from './item.controller';
import { ItemService } from './item.service';
import { KindRegistry } from './kind-registry';

/**
 * The one place that knows every kind. A new kind is its own feature module
 * plus one entry in the `KIND_HANDLERS` list here. `AnalysisModule` imports
 * this module, so nothing cycles.
 */
@Module({
  // AuthModule: the controller uses AccessTokenGuard.
  imports: [AuthModule, AnalysisCoreModule, CalendarModule, VocabularyModule],
  controllers: [ItemController],
  providers: [
    {
      provide: KIND_HANDLERS,
      useFactory: (
        calendar: CalendarHandler,
        vocabulary: VocabularyHandler,
      ): KindHandler[] => [calendar, vocabulary],
      inject: [CalendarHandler, VocabularyHandler],
    },
    KindRegistry,
    ItemService,
  ],
  exports: [KindRegistry, ItemService],
})
export class ItemsModule {}
