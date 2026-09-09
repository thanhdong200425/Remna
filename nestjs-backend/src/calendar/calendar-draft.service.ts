import { HttpStatus, Injectable } from '@nestjs/common';
import { DateTime, IANAZone } from 'luxon';
import { AnalysisApiException } from '../analysis/analysis-api.exception';
import type {
  AgentExtraction,
  AnalysisContext,
} from '../analysis/analysis.schemas';
import {
  type CalendarDraft,
  type CalendarWarning,
  type ReservationDraft,
  calendarDraftSchema,
  reservationDraftSchema,
} from './calendar.schemas';

export type FinalCalendarValues = {
  draft: ReservationDraft;
  startAt: Date;
  endAt: Date;
};

@Injectable()
export class CalendarDraftService {
  fromExtraction(
    extraction: AgentExtraction,
    context: AnalysisContext,
  ): CalendarDraft {
    const review = new Set(extraction.needsReviewFields);
    const warnings = new Set<CalendarWarning>();
    const timeZone = this.validTimeZone(extraction.timeZone)
      ? extraction.timeZone
      : context.timeZone;

    if (extraction.timeZone && !this.validTimeZone(extraction.timeZone)) {
      review.add('timeZone');
    }
    if (extraction.multipleEventsDetected) warnings.add('multiple_events');
    if (extraction.allDayDetected) warnings.add('all_day_needs_time');
    if (extraction.recurrenceDetected)
      warnings.add('recurrence_reduced_to_single');

    const title = this.nullWhenBlank(extraction.title);
    const startDate = this.validDate(extraction.startDate)
      ? extraction.startDate
      : null;
    const startTime = this.validTime(extraction.startTime)
      ? extraction.startTime
      : null;
    if (!title) review.add('title');
    if (!startDate) review.add('startDate');
    if (!startTime) review.add('startTime');

    let endDate = this.validDate(extraction.endDate)
      ? extraction.endDate
      : null;
    let endTime = this.validTime(extraction.endTime)
      ? extraction.endTime
      : null;
    const start = this.localDateTime(startDate, startTime, timeZone);

    if (start && extraction.durationMinutes) {
      const end = start.plus({ minutes: extraction.durationMinutes });
      endDate = end.toFormat('yyyy-MM-dd');
      endTime = end.toFormat('HH:mm');
    } else if (start && endTime && !endDate) {
      endDate = startDate;
    } else if (start && (!endDate || !endTime)) {
      const end = start.plus({ hours: 1 });
      endDate = end.toFormat('yyyy-MM-dd');
      endTime = end.toFormat('HH:mm');
    }

    const end = this.localDateTime(endDate, endTime, timeZone);
    if (start && end && end <= start) {
      review.add('endDate');
      review.add('endTime');
    }
    const now = DateTime.fromISO(context.now, { setZone: true });
    if (start?.isValid && now.isValid && start.toUTC() < now.toUTC()) {
      warnings.add('past_start');
      review.add('startDate');
      review.add('startTime');
    }

    return calendarDraftSchema.parse({
      title,
      startDate,
      startTime,
      endDate,
      endTime,
      timeZone,
      location: this.nullWhenBlank(extraction.location),
      notes: this.nullWhenBlank(extraction.notes),
      reminderMinutesBeforeStart: extraction.reminderMinutesBeforeStart,
      needsReviewFields: [...review],
      warnings: [...warnings],
    });
  }

  validateReservation(input: unknown): FinalCalendarValues {
    const parsed = reservationDraftSchema.safeParse(input);
    if (!parsed.success) {
      throw new AnalysisApiException(
        HttpStatus.UNPROCESSABLE_ENTITY,
        'INVALID_CALENDAR_DRAFT',
        'Review the highlighted calendar fields.',
        Object.fromEntries(
          parsed.error.issues.map((issue) => [
            issue.path.join('.'),
            issue.message,
          ]),
        ),
      );
    }

    const draft: ReservationDraft = {
      ...parsed.data,
      title: this.nullWhenBlank(parsed.data.title),
      location: this.nullWhenBlank(parsed.data.location),
      notes: this.nullWhenBlank(parsed.data.notes),
    };
    const fieldErrors: Record<string, string> = {};
    if (!draft.title) fieldErrors.title = 'Title is required.';
    if (!draft.startDate) fieldErrors.startDate = 'Start date is required.';
    if (!draft.startTime) fieldErrors.startTime = 'Start time is required.';
    if (!this.validTimeZone(draft.timeZone))
      fieldErrors.timeZone = 'Enter a valid IANA timezone.';

    const start = this.localDateTime(
      draft.startDate,
      draft.startTime,
      draft.timeZone,
    );
    const end = this.localDateTime(
      draft.endDate,
      draft.endTime,
      draft.timeZone,
    );
    if (!start)
      fieldErrors.startDate = 'Enter a valid local start date and time.';
    if (!end) fieldErrors.endDate = 'Enter a valid local end date and time.';
    if (start && end && end <= start)
      fieldErrors.endTime = 'End time must be after start time.';

    if (Object.keys(fieldErrors).length > 0 || !start || !end || !draft.title) {
      throw new AnalysisApiException(
        HttpStatus.UNPROCESSABLE_ENTITY,
        'INVALID_CALENDAR_DRAFT',
        'Review the highlighted calendar fields.',
        fieldErrors,
      );
    }

    return {
      draft: { ...draft, title: draft.title },
      startAt: start.toJSDate(),
      endAt: end.toJSDate(),
    };
  }

  private localDateTime(
    date: string | null,
    time: string | null,
    zone: string,
  ): DateTime | null {
    if (!date || !time || !this.validTimeZone(zone)) return null;
    const value = DateTime.fromISO(`${date}T${time}`, { zone });
    return value.isValid ? value : null;
  }

  private validDate(value: string | null): value is string {
    return Boolean(
      value &&
      DateTime.fromFormat(value, 'yyyy-MM-dd', { zone: 'UTC' }).isValid,
    );
  }

  private validTime(value: string | null): value is string {
    return Boolean(
      value && DateTime.fromFormat(value, 'HH:mm', { zone: 'UTC' }).isValid,
    );
  }

  private validTimeZone(value: string | null): value is string {
    return Boolean(value && IANAZone.isValidZone(value));
  }

  private nullWhenBlank(value: string | null): string | null {
    const trimmed = value?.trim();
    return trimmed ? trimmed : null;
  }
}
