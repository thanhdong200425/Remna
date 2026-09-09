/**
 * The draft stores wall-clock strings (`YYYY-MM-DD`, `HH:mm`) interpreted in the
 * draft's own timezone. Pickers work in `Date`, so every conversion here treats
 * the Date purely as a carrier of calendar components and never shifts them
 * across zones — reading a component back always returns what the user picked.
 */

function pad(value: number): string {
  return value.toString().padStart(2, "0");
}

export function parseIsoDate(
  value: string | null,
): [number, number, number] | null {
  if (!value || !/^\d{4}-\d{2}-\d{2}$/.test(value)) return null;
  const [year, month, day] = value.split("-").map(Number);
  const date = new Date(year, month - 1, day);
  if (
    date.getFullYear() !== year ||
    date.getMonth() !== month - 1 ||
    date.getDate() !== day
  ) {
    return null;
  }
  return [year, month, day];
}

export function parseClockTime(value: string | null): [number, number] | null {
  if (!value || !/^([01]\d|2[0-3]):[0-5]\d$/.test(value)) return null;
  const [hours, minutes] = value.split(":").map(Number);
  return [hours, minutes];
}

/** A Date seeded with the draft's components, falling back to `now`. */
export function toPickerDate(
  date: string | null,
  time: string | null,
  now: Date = new Date(),
): Date {
  const parsedDate = parseIsoDate(date);
  const parsedTime = parseClockTime(time);
  const [year, month, day] = parsedDate ?? [
    now.getFullYear(),
    now.getMonth() + 1,
    now.getDate(),
  ];
  const [hours, minutes] = parsedTime ?? [now.getHours(), 0];
  return new Date(year, month - 1, day, hours, minutes, 0, 0);
}

export function toIsoDate(value: Date): string {
  return `${value.getFullYear()}-${pad(value.getMonth() + 1)}-${pad(value.getDate())}`;
}

export function toClockTime(value: Date): string {
  return `${pad(value.getHours())}:${pad(value.getMinutes())}`;
}

export function formatDateLabel(value: string | null): string | null {
  const parsed = parseIsoDate(value);
  if (!parsed) return null;
  const [year, month, day] = parsed;
  return new Intl.DateTimeFormat(undefined, {
    weekday: "short",
    month: "short",
    day: "numeric",
  }).format(new Date(year, month - 1, day));
}

export function formatTimeLabel(value: string | null): string | null {
  const parsed = parseClockTime(value);
  if (!parsed) return null;
  const [hours, minutes] = parsed;
  return new Intl.DateTimeFormat(undefined, {
    hour: "numeric",
    minute: "2-digit",
  }).format(new Date(2000, 0, 1, hours, minutes));
}

/** Minutes between two wall-clock pairs, or null when either side is incomplete. */
export function durationMinutes(
  startDate: string | null,
  startTime: string | null,
  endDate: string | null,
  endTime: string | null,
): number | null {
  const start = parseIsoDate(startDate);
  const startClock = parseClockTime(startTime);
  const end = parseIsoDate(endDate);
  const endClock = parseClockTime(endTime);
  if (!start || !startClock || !end || !endClock) return null;

  const from = new Date(
    start[0],
    start[1] - 1,
    start[2],
    startClock[0],
    startClock[1],
  );
  const to = new Date(end[0], end[1] - 1, end[2], endClock[0], endClock[1]);
  const minutes = Math.round((to.valueOf() - from.valueOf()) / 60_000);
  return Number.isFinite(minutes) ? minutes : null;
}

export function formatDuration(minutes: number | null): string | null {
  if (minutes === null || minutes <= 0) return null;
  if (minutes < 60) return `${minutes} min`;
  const hours = Math.floor(minutes / 60);
  const rest = minutes % 60;
  if (hours < 24) return rest === 0 ? `${hours} hr` : `${hours} hr ${rest} min`;
  const days = Math.floor(hours / 24);
  const restHours = hours % 24;
  return restHours === 0 ? `${days} d` : `${days} d ${restHours} hr`;
}

/** Shifts a wall-clock pair by whole minutes, keeping both halves in step. */
export function addMinutes(
  date: string,
  time: string,
  minutes: number,
): { date: string; time: string } | null {
  const parsedDate = parseIsoDate(date);
  const parsedTime = parseClockTime(time);
  if (!parsedDate || !parsedTime) return null;

  const shifted = new Date(
    parsedDate[0],
    parsedDate[1] - 1,
    parsedDate[2],
    parsedTime[0],
    parsedTime[1] + minutes,
  );
  return { date: toIsoDate(shifted), time: toClockTime(shifted) };
}
