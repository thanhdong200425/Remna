import { DateTime, IANAZone } from 'luxon';
import { z } from 'zod';

/** A wall-clock date, `2026-10-17`, with no time zone. */
export const localDateSchema = z
  .string()
  .regex(/^\d{4}-\d{2}-\d{2}$/)
  .nullable();

/** A wall-clock time, `17:00`, with no time zone. */
export const localTimeSchema = z
  .string()
  .regex(/^([01]\d|2[0-3]):[0-5]\d$/)
  .nullable();

/** The regex lets `2026-02-31` through. This does not. */
export function isLocalDate(value: string | null): value is string {
  return Boolean(
    value && DateTime.fromFormat(value, 'yyyy-MM-dd', { zone: 'UTC' }).isValid,
  );
}

export function isLocalTime(value: string | null): value is string {
  return Boolean(
    value && DateTime.fromFormat(value, 'HH:mm', { zone: 'UTC' }).isValid,
  );
}

export function isTimeZone(value: string | null): value is string {
  return Boolean(value && IANAZone.isValidZone(value));
}

export function nullWhenBlank(value: string | null | undefined): string | null {
  const trimmed = value?.trim();
  return trimmed ? trimmed : null;
}
