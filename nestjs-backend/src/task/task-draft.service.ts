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
  MAX_TASKS,
  type TaskCard,
  type TaskDraft,
  taskCardSchema,
  taskDraftSchema,
} from './task.schemas';

/** A task the user confirmed: a title is there. */
export type ValidTask = TaskCard & { title: string };

@Injectable()
export class TaskDraftService {
  fromExtraction(
    extraction: AgentExtraction,
    context: AnalysisContext,
  ): TaskDraft {
    const candidates = this.usableTasks(extraction);
    this.assertAny(candidates);
    return taskDraftSchema.parse({ candidates, timeZone: context.timeZone });
  }

  /**
   * The same check, callable from inside the agent's retry loop.
   * `fromExtraction` runs after the retries are over, so alone it would turn
   * an extraction the agent could repeat into a failed analysis.
   */
  assertUsable(extraction: AgentExtraction): void {
    this.assertAny(this.usableTasks(extraction));
  }

  /** The values of `finalize`. They come from the user, who can change every field. */
  validateItem(input: unknown): ValidTask {
    const parsed = taskCardSchema.safeParse(input);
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
    const { dueDate, dueTime } = parsed.data;
    if (!title) fieldErrors.title = 'Title is required.';
    if (dueDate && !isLocalDate(dueDate)) {
      fieldErrors.dueDate = 'This is not a date.';
    }
    if (dueTime && !dueDate) {
      fieldErrors.dueDate = 'Add a due date for this time.';
    }
    if (!title || Object.keys(fieldErrors).length > 0) {
      throw this.invalid(fieldErrors);
    }

    return { title, dueDate, dueTime, note: nullWhenBlank(parsed.data.note) };
  }

  /** Every task with a title, each one once, at most five. */
  private usableTasks(extraction: AgentExtraction): TaskCard[] {
    const tasks: TaskCard[] = [];
    const seen = new Set<string>();

    for (const candidate of extraction.tasks) {
      const task = this.clean(candidate);
      if (!task) continue;
      const key = `${task.title}\n${task.dueDate ?? ''}`.toLocaleLowerCase();
      if (seen.has(key)) continue;
      seen.add(key);
      tasks.push(task);
    }

    return tasks.slice(0, MAX_TASKS);
  }

  private assertAny(tasks: TaskCard[]): void {
    // The agent can repeat this: it said "task" but gave nothing to show.
    if (tasks.length === 0) {
      throw new InvalidAgentOutputError('Gemini returned no usable task');
    }
  }

  /**
   * Trimmed values, or null for a task with no title. A date that does not
   * exist is dropped, and so is a time with no date: the user adds them.
   */
  private clean(task: TaskCard): TaskCard | null {
    const title = nullWhenBlank(task.title);
    if (!title) return null;
    const dueDate = isLocalDate(task.dueDate) ? task.dueDate : null;
    const dueTime = dueDate && isLocalTime(task.dueTime) ? task.dueTime : null;
    return { title, dueDate, dueTime, note: nullWhenBlank(task.note) };
  }

  private invalid(fieldErrors: Record<string, string>): AnalysisApiException {
    return new AnalysisApiException(
      HttpStatus.UNPROCESSABLE_ENTITY,
      'INVALID_TASK_DRAFT',
      'Review the highlighted task fields.',
      fieldErrors,
    );
  }
}
