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
import { ReminderDraftService } from './reminder-draft.service';
import {
  type ReminderDraft,
  reminderDraftSchema,
  reminderItemPayloadSchema,
} from './reminder.schemas';

@Injectable()
export class ReminderHandler implements KindHandler {
  readonly kind = AnalysisKind.REMINDER;
  readonly wireKind = 'reminder';

  constructor(private readonly draftService: ReminderDraftService) {}

  assertUsable(extraction: AgentExtraction): void {
    this.draftService.assertUsable(extraction);
  }

  draftFromExtraction(
    extraction: AgentExtraction,
    context: AnalysisContext,
  ): ReminderDraft {
    return this.draftService.fromExtraction(extraction, context);
  }

  parseDraft(draft: unknown): ReminderDraft {
    return reminderDraftSchema.parse(draft);
  }

  /**
   * Every field comes from the request: the user can change each one, and can
   * choose another reminder of the draft. The time zone comes from the draft.
   * The calendar event id is linked later, from the saved reminder.
   */
  buildItem(analysis: AnalysisRecord, input: unknown): NewItem {
    const reminder = this.draftService.validateItem(input);
    return {
      externalId: null,
      payload: reminderItemPayloadSchema.parse({
        ...reminder,
        timeZone: this.parseDraft(analysis.draft).timeZone,
      }),
    };
  }

  /** `calendarEventId` is `Item.externalId`: null until the app added the reminder to the calendar. */
  itemFields(item: ItemRecord): Record<string, unknown> {
    return {
      ...reminderItemPayloadSchema.parse(item.payload),
      calendarEventId: item.externalId,
    };
  }
}
