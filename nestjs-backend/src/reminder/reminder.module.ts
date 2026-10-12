import { Module } from '@nestjs/common';
import { ReminderDraftService } from './reminder-draft.service';
import { ReminderHandler } from './reminder.handler';

@Module({
  providers: [ReminderDraftService, ReminderHandler],
  exports: [ReminderDraftService, ReminderHandler],
})
export class ReminderModule {}
