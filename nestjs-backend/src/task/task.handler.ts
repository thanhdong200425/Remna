import { Injectable } from '@nestjs/common';
import type {
  AnalysisRecord,
  ItemRecord,
} from '../analysis/analysis.repository';
import type {
  AgentExtraction,
  AnalysisContext,
} from '../analysis/analysis.schemas';
import type { KindHandler, NewItem } from '../analysis/kind-handler';
import { AnalysisKind } from '../generated/prisma/client';
import { TaskDraftService } from './task-draft.service';
import {
  type TaskDraft,
  taskDraftSchema,
  taskItemPayloadSchema,
} from './task.schemas';

@Injectable()
export class TaskHandler implements KindHandler {
  readonly kind = AnalysisKind.TASK;
  readonly wireKind = 'task';

  constructor(private readonly draftService: TaskDraftService) {}

  assertUsable(extraction: AgentExtraction): void {
    this.draftService.assertUsable(extraction);
  }

  draftFromExtraction(
    extraction: AgentExtraction,
    context: AnalysisContext,
  ): TaskDraft {
    return this.draftService.fromExtraction(extraction, context);
  }

  parseDraft(draft: unknown): TaskDraft {
    return taskDraftSchema.parse(draft);
  }

  /**
   * Every field comes from the request: the user can change each one, and can
   * choose another task of the draft. The time zone comes from the draft. The
   * calendar event id is linked later, from the saved task.
   */
  buildItem(analysis: AnalysisRecord, input: unknown): NewItem {
    const task = this.draftService.validateItem(input);
    return {
      externalId: null,
      payload: taskItemPayloadSchema.parse({
        ...task,
        timeZone: this.parseDraft(analysis.draft).timeZone,
      }),
    };
  }

  /** `calendarEventId` is `Item.externalId`: null until the app added the task to the calendar. */
  itemFields(item: ItemRecord): Record<string, unknown> {
    return {
      ...taskItemPayloadSchema.parse(item.payload),
      calendarEventId: item.externalId,
    };
  }
}
