import { Module } from '@nestjs/common';
import { TaskDraftService } from './task-draft.service';
import { TaskHandler } from './task.handler';

@Module({
  providers: [TaskDraftService, TaskHandler],
  exports: [TaskDraftService, TaskHandler],
})
export class TaskModule {}
