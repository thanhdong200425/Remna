import { fetch } from "expo/fetch";
import { File } from "expo-file-system";

import type {
  AnalyzeResponse,
  CalendarItemEnvelope,
  DraftAnalysis,
  PendingScreenshot,
  ReservationDraft,
  ReservationResponse,
} from "@/types/calendar";

const configuredApiUrl = process.env.EXPO_PUBLIC_NESTJS_API_URL;

export class ApiError extends Error {
  constructor(
    message: string,
    public readonly status: number,
    public readonly code: string,
    public readonly fieldErrors?: Record<string, string>,
  ) {
    super(message);
    this.name = "ApiError";
  }
}

function apiUrl(path: string): string {
  if (!configuredApiUrl) {
    throw new ApiError(
      "EXPO_PUBLIC_NESTJS_API_URL is not configured.",
      0,
      "API_NOT_CONFIGURED",
    );
  }
  return `${configuredApiUrl.replace(/\/$/, "")}${path}`;
}

async function readJson<T>(response: Response): Promise<T> {
  const body = (await response.json().catch(() => null)) as
    | (T & {
        code?: string;
        message?: string;
        fieldErrors?: Record<string, string>;
      })
    | null;
  if (!response.ok) {
    throw new ApiError(
      body?.message ?? "The request failed.",
      response.status,
      body?.code ?? "REQUEST_FAILED",
      body?.fieldErrors,
    );
  }
  if (!body) {
    throw new ApiError(
      "The backend returned an empty response.",
      0,
      "EMPTY_RESPONSE",
    );
  }
  return body;
}

export async function analyzeScreenshot(
  pending: PendingScreenshot,
): Promise<AnalyzeResponse> {
  const form = new FormData();
  form.append("screenshot", new File(pending.uri), pending.name);
  form.append(
    "context",
    JSON.stringify({
      now: new Date().toISOString(),
      timeZone: Intl.DateTimeFormat().resolvedOptions().timeZone,
      locale: Intl.DateTimeFormat().resolvedOptions().locale,
    }),
  );

  try {
    const response = await fetch(apiUrl("/calendar-analyses"), {
      method: "POST",
      headers: { "Idempotency-Key": pending.idempotencyKey },
      body: form,
      signal: AbortSignal.timeout(125_000),
    });
    return readJson<AnalyzeResponse>(response);
  } catch (error) {
    console.error({ error });
    if (error instanceof ApiError) throw error;
    throw new ApiError(
      "Cannot reach the local Remna backend. Keep this screen open and retry.",
      0,
      "NETWORK_ERROR",
    );
  }
}

export async function reserveDraft(
  analysisId: string,
  draft: ReservationDraft,
): Promise<ReservationResponse> {
  const response = await fetch(
    apiUrl(`/calendar-analyses/${analysisId}/reservation`),
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(draft),
    },
  );
  return readJson<ReservationResponse>(response);
}

export async function finalizeDraft(
  analysisId: string,
  androidCalendarId: string,
  androidEventId: string,
): Promise<CalendarItemEnvelope> {
  const response = await fetch(
    apiUrl(`/calendar-analyses/${analysisId}/finalize`),
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ androidCalendarId, androidEventId }),
    },
  );
  return readJson<CalendarItemEnvelope>(response);
}

export async function cancelDraft(analysisId: string): Promise<void> {
  const response = await fetch(apiUrl(`/calendar-analyses/${analysisId}`), {
    method: "DELETE",
  });
  if (!response.ok && response.status !== 404) await readJson<never>(response);
}

export async function listCalendarItems(): Promise<CalendarItemEnvelope[]> {
  const response = await fetch(apiUrl("/calendar-items"));
  return readJson<CalendarItemEnvelope[]>(response);
}

export async function getCalendarItem(
  id: string,
): Promise<CalendarItemEnvelope> {
  const response = await fetch(apiUrl(`/calendar-items/${id}`));
  return readJson<CalendarItemEnvelope>(response);
}

export async function deleteCalendarItem(id: string): Promise<void> {
  const response = await fetch(apiUrl(`/calendar-items/${id}`), {
    method: "DELETE",
  });
  if (!response.ok && response.status !== 404) await readJson<never>(response);
}

export function screenshotUrl(relativeUrl: string): string {
  const origin = apiUrl("").replace(/\/api$/, "");
  return `${origin}${relativeUrl}`;
}

export function asDraft(response: AnalyzeResponse): DraftAnalysis | null {
  return response.outcome === "draft" ? response : null;
}
