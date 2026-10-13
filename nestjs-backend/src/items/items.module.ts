import { Module } from '@nestjs/common';
import { AnalysisCoreModule } from '../analysis/analysis-core.module';
import { KIND_HANDLERS, type KindHandler } from '../analysis/kind-handler';
import { AuthModule } from '../auth/auth.module';
import { CalendarHandler } from '../calendar/calendar.handler';
import { CalendarModule } from '../calendar/calendar.module';
import { ContactHandler } from '../contact/contact.handler';
import { ContactModule } from '../contact/contact.module';
import { NoteHandler } from '../note/note.handler';
import { NoteModule } from '../note/note.module';
import { PlaceHandler } from '../place/place.handler';
import { PlaceModule } from '../place/place.module';
import { ReminderHandler } from '../reminder/reminder.handler';
import { ReminderModule } from '../reminder/reminder.module';
import { TaskHandler } from '../task/task.handler';
import { TaskModule } from '../task/task.module';
import { VocabularyHandler } from '../vocabulary/vocabulary.handler';
import { VocabularyModule } from '../vocabulary/vocabulary.module';
import { ItemController } from './item.controller';
import { ItemService } from './item.service';
import { KindRegistry } from './kind-registry';

/**
 * The one module that knows every handler. A new kind is its own feature
 * module plus one entry in the `KIND_HANDLERS` list here. `AnalysisModule`
 * imports this module, so nothing cycles. The kind also needs a name in
 * `WIRE_KINDS`, its fields in the agent output, and its rules in the prompt.
 */
@Module({
  // AuthModule: the controller uses AccessTokenGuard.
  imports: [
    AuthModule,
    AnalysisCoreModule,
    CalendarModule,
    VocabularyModule,
    PlaceModule,
    ContactModule,
    TaskModule,
    ReminderModule,
    NoteModule,
  ],
  controllers: [ItemController],
  providers: [
    {
      provide: KIND_HANDLERS,
      useFactory: (
        calendar: CalendarHandler,
        vocabulary: VocabularyHandler,
        place: PlaceHandler,
        contact: ContactHandler,
        task: TaskHandler,
        reminder: ReminderHandler,
        note: NoteHandler,
      ): KindHandler[] => [
        calendar,
        vocabulary,
        place,
        contact,
        task,
        reminder,
        note,
      ],
      inject: [
        CalendarHandler,
        VocabularyHandler,
        PlaceHandler,
        ContactHandler,
        TaskHandler,
        ReminderHandler,
        NoteHandler,
      ],
    },
    KindRegistry,
    ItemService,
  ],
  exports: [KindRegistry, ItemService],
})
export class ItemsModule {}
