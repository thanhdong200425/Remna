import { fetch } from "expo/fetch";
import { File } from "expo-file-system";

import type {
  AnalyzeResponse,
  DraftAnalysis,
  PendingScreenshot,
} from "@/types/analysis";
import type {
  CalendarItemEnvelope,
  ReservationDraft,
  ReservationResponse,
} from "@/types/calendar";
import type {
  VocabularyCard,
  VocabularyItemEnvelope,
  VocabularySelectionResponse,
} from "@/types/vocabulary";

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

function postJson<T>(path: string, body: unknown): Promise<T> {
  return fetch(apiUrl(path), {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(body),
  }).then((response) => readJson<T>(response));
}

async function deleteJson(path: string): Promise<void> {
  const response = await fetch(apiUrl(path), { method: "DELETE" });
  if (!response.ok && response.status !== 404) await readJson<never>(response);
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
    const response = await fetch(apiUrl("/analyses"), {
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

export function reserveDraft(
  analysisId: string,
  draft: ReservationDraft,
): Promise<ReservationResponse> {
  return postJson<ReservationResponse>(
    `/analyses/${analysisId}/reservation`,
    draft,
  );
}

export function finalizeCalendarDraft(
  analysisId: string,
  androidCalendarId: string,
  androidEventId: string,
): Promise<CalendarItemEnvelope> {
  return postJson<CalendarItemEnvelope>(`/analyses/${analysisId}/finalize`, {
    androidCalendarId,
    androidEventId,
  });
}

/**
 * The typed-word fallback. Tapping a listed candidate never comes here — its
 * card already arrived with the analysis.
 */
export function submitTypedTerm(
  analysisId: string,
  term: string,
): Promise<VocabularySelectionResponse> {
  return postJson<VocabularySelectionResponse>(
    `/analyses/${analysisId}/selection`,
    { term },
  );
}

export function finalizeVocabularyDraft(
  analysisId: string,
  card: VocabularyCard,
): Promise<VocabularyItemEnvelope> {
  return postJson<VocabularyItemEnvelope>(
    `/analyses/${analysisId}/finalize`,
    card,
  );
}

export function cancelDraft(analysisId: string): Promise<void> {
  return deleteJson(`/analyses/${analysisId}`);
}

export async function listCalendarItems(): Promise<CalendarItemEnvelope[]> {
  return readJson<CalendarItemEnvelope[]>(
    await fetch(apiUrl("/calendar-items")),
  );
}

export async function getCalendarItem(
  id: string,
): Promise<CalendarItemEnvelope> {
  return readJson<CalendarItemEnvelope>(
    await fetch(apiUrl(`/calendar-items/${id}`)),
  );
}

export function deleteCalendarItem(id: string): Promise<void> {
  return deleteJson(`/calendar-items/${id}`);
}

export async function listVocabularyItems(): Promise<VocabularyItemEnvelope[]> {
  return readJson<VocabularyItemEnvelope[]>(
    await fetch(apiUrl("/vocabulary-items")),
  );
}

export async function getVocabularyItem(
  id: string,
): Promise<VocabularyItemEnvelope> {
  return readJson<VocabularyItemEnvelope>(
    await fetch(apiUrl(`/vocabulary-items/${id}`)),
  );
}

export function deleteVocabularyItem(id: string): Promise<void> {
  return deleteJson(`/vocabulary-items/${id}`);
}

export function screenshotUrl(relativeUrl: string): string {
  const origin = apiUrl("").replace(/\/api$/, "");
  return `${origin}${relativeUrl}`;
}

export function asDraft(response: AnalyzeResponse): DraftAnalysis | null {
  return response.outcome === "draft" ? response : null;
}
