import { HttpStatus, Injectable } from '@nestjs/common';
import { AnalysisApiException } from '../analysis/analysis-api.exception';
import { InvalidAgentOutputError } from '../analysis/analysis-agent.service';
import type {
  AgentExtraction,
  AnalysisContext,
} from '../analysis/analysis.schemas';
import {
  isLocalDate,
  isLocalTime,
  nullWhenBlank,
} from '../analysis/local-date-time';
import {
  MAX_REMINDERS,
  type ReminderCard,
  type ReminderDraft,
  reminderCardSchema,
  reminderDraftSchema,
} from './reminder.schemas';

/** A reminder the user confirmed: every value but the note is there. */
export type ValidReminder = {
  title: string;
  date: string;
  time: string;
  note: string | null;
};

@Injectable()
export class ReminderDraftService {
  fromExtraction(
    extraction: AgentExtraction,
    context: AnalysisContext,
  ): ReminderDraft {
    const candidates = this.usableReminders(extraction);
    this.assertAny(candidates);
    return reminderDraftSchema.parse({
      candidates,
      timeZone: context.timeZone,
    });
  }

  /**
   * The same check, callable from inside the agent's retry loop.
   * `fromExtraction` runs after the retries are over, so alone it would turn
   * an extraction the agent could repeat into a failed analysis.
   */
  assertUsable(extraction: AgentExtraction): void {
    this.assertAny(this.usableReminders(extraction));
  }

  /**
   * The values of `finalize`. They come from the user, who can change every
   * field. A time that has passed is allowed: the app warns, the user decides.
   */
  validateItem(input: unknown): ValidReminder {
    const parsed = reminderCardSchema.safeParse(input);
    if (!parsed.success) {
      throw this.invalid(
        Object.fromEntries(
          parsed.error.issues.map((issue) => [
            issue.path.join('.'),
            issue.message,
          ]),
        ),
      );
    }

    const fieldErrors: Record<string, string> = {};
    const title = nullWhenBlank(parsed.data.title);
    const { date, time } = parsed.data;
    if (!title) fieldErrors.title = 'Title is required.';
    if (!date) fieldErrors.date = 'Date is required.';
    else if (!isLocalDate(date)) fieldErrors.date = 'This is not a date.';
    if (!time) fieldErrors.time = 'Time is required.';
    if (!title || !date || !time || Object.keys(fieldErrors).length > 0) {
      throw this.invalid(fieldErrors);
    }

    return { title, date, time, note: nullWhenBlank(parsed.data.note) };
  }

  /** Every reminder with a title, each one once, at most five. */
  private usableReminders(extraction: AgentExtraction): ReminderCard[] {
    const reminders: ReminderCard[] = [];
    const seen = new Set<string>();

    for (const candidate of extraction.reminders) {
      const reminder = this.clean(candidate);
      if (!reminder) continue;
      const key =
        `${reminder.title}\n${reminder.date ?? ''}\n${reminder.time ?? ''}`.toLocaleLowerCase();
      if (seen.has(key)) continue;
      seen.add(key);
      reminders.push(reminder);
    }

    return reminders.slice(0, MAX_REMINDERS);
  }

  private assertAny(reminders: ReminderCard[]): void {
    // The agent can repeat this: it said "reminder" but gave nothing to show.
    if (reminders.length === 0) {
      throw new InvalidAgentOutputError('Gemini returned no usable reminder');
    }
  }

  /**
   * Trimmed values, or null for a reminder with no title. A date that does
   * not exist is dropped: the user adds it on the review screen.
   */
  private clean(reminder: ReminderCard): ReminderCard | null {
    const title = nullWhenBlank(reminder.title);
    if (!title) return null;
    return {
      title,
      date: isLocalDate(reminder.date) ? reminder.date : null,
      time: isLocalTime(reminder.time) ? reminder.time : null,
      note: nullWhenBlank(reminder.note),
    };
  }

  private invalid(fieldErrors: Record<string, string>): AnalysisApiException {
    return new AnalysisApiException(
      HttpStatus.UNPROCESSABLE_ENTITY,
      'INVALID_REMINDER_DRAFT',
      'Review the highlighted reminder fields.',
      fieldErrors,
    );
  }
}
