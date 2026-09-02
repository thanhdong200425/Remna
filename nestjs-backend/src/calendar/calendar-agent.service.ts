import { Injectable } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { HumanMessage } from '@langchain/core/messages';
import { ChatGoogle } from '@langchain/google';
import { createAgent, providerStrategy } from 'langchain';
import {
  type AgentExtraction,
  type AnalysisContext,
  agentExtractionSchema,
} from './calendar.schemas';
import type { SupportedImageMimeType } from './image-storage.service';

export const CALENDAR_MODEL = 'gemini-3.5-flash-lite';
const ATTEMPT_TIMEOUT_MS = 60_000;
const MAX_ATTEMPTS = 2;

export class InvalidAgentOutputError extends Error {
  constructor(message: string) {
    super(message);
    this.name = 'InvalidAgentOutputError';
  }
}

export type CalendarAgentResult = {
  extraction: AgentExtraction;
  attemptCount: number;
};

export interface CalendarAgent {
  analyze(
    bytes: Buffer,
    mimeType: SupportedImageMimeType,
    context: AnalysisContext,
  ): Promise<CalendarAgentResult>;
}

@Injectable()
export class LangChainCalendarAgent implements CalendarAgent {
  private readonly apiKey?: string;

  constructor(config: ConfigService) {
    this.apiKey = config.get<string>('GOOGLE_API_KEY');
  }

  async analyze(
    bytes: Buffer,
    mimeType: SupportedImageMimeType,
    context: AnalysisContext,
  ): Promise<CalendarAgentResult> {
    if (!this.apiKey || this.apiKey.startsWith('replace-with-')) {
      throw new Error('GOOGLE_API_KEY is not configured');
    }

    let lastError: unknown;
    for (let attempt = 1; attempt <= MAX_ATTEMPTS; attempt += 1) {
      try {
        const extraction = await this.invoke(bytes, mimeType, context);
        return { extraction, attemptCount: attempt };
      } catch (error) {
        lastError = error;
        if (attempt === MAX_ATTEMPTS || !this.isRetryable(error)) {
          throw error;
        }
      }
    }

    throw lastError;
  }

  private async invoke(
    bytes: Buffer,
    mimeType: SupportedImageMimeType,
    context: AnalysisContext,
  ): Promise<AgentExtraction> {
    try {
      const model = new ChatGoogle(CALENDAR_MODEL, {
        apiKey: this.apiKey,
        temperature: 0,
        maxOutputTokens: 2_048,
      });
      const agent = createAgent({
        model,
        tools: [],
        responseFormat: providerStrategy(agentExtractionSchema),
        systemPrompt: [
          'You extract one calendar event from a screenshot for Remna.',
          'Never invent missing information. Use null and needsReviewFields.',
          'If several events exist, choose the most prominent or actionable one and set multipleEventsDetected.',
          'Preserve title, location, and notes in their source language.',
          'Return unsupported for a non-calendar or unreadable screenshot.',
          'For all-day events, keep the date, leave startTime null, and set allDayDetected.',
          'For recurring events, extract the first occurrence and set recurrenceDetected.',
          'Do not include analysis, reasoning, or extra prose.',
        ].join(' '),
      });

      const result = await agent.invoke(
        {
          messages: [
            new HumanMessage({
              contentBlocks: [
                {
                  type: 'image',
                  data: bytes.toString('base64'),
                  mimeType,
                },
                {
                  type: 'text',
                  text: [
                    `Current local datetime: ${context.now}`,
                    `Device IANA timezone: ${context.timeZone}`,
                    `Device locale: ${context.locale}`,
                    'Resolve relative dates and omitted years against this context.',
                    'If the screenshot omits a timezone, return null so the backend can use the device timezone.',
                  ].join('\n'),
                },
              ],
            }),
          ],
        },
        { signal: AbortSignal.timeout(ATTEMPT_TIMEOUT_MS) },
      );

      const parsed = agentExtractionSchema.safeParse(result.structuredResponse);
      if (!parsed.success) {
        throw new InvalidAgentOutputError(
          'Gemini returned invalid calendar data',
        );
      }
      return parsed.data;
    } catch (error) {
      console.error({ error: error as Error });
      throw error;
    }
  }

  private isRetryable(error: unknown): boolean {
    if (error instanceof InvalidAgentOutputError) {
      return true;
    }
    if (error instanceof TypeError || this.isAbortError(error)) {
      return true;
    }
    const status = this.readStatus(error);
    return status === 429 || (status !== null && status >= 500);
  }

  private isAbortError(error: unknown): boolean {
    return (
      error instanceof Error &&
      (error.name === 'AbortError' || error.name === 'TimeoutError')
    );
  }

  private readStatus(error: unknown): number | null {
    if (!error || typeof error !== 'object' || !('status' in error)) {
      return null;
    }
    const status = (error as { status?: unknown }).status;
    return typeof status === 'number' ? status : null;
  }
}
