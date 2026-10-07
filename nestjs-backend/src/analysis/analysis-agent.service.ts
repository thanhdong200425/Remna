import { Injectable } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { HumanMessage } from '@langchain/core/messages';
import { ChatGoogle } from '@langchain/google';
import { createAgent, providerStrategy } from 'langchain';
import type { ZodType } from 'zod';
import {
  type TermDefinition,
  termDefinitionSchema,
} from '../vocabulary/vocabulary.schemas';
import {
  type AgentExtraction,
  type AnalysisContext,
  agentExtractionSchema,
} from './analysis.schemas';
import type { SupportedImageMimeType } from './image-storage.service';

export const ANALYSIS_MODEL = 'gemini-3.5-flash-lite';
const ATTEMPT_TIMEOUT_MS = 60_000;
const MAX_ATTEMPTS = 2;

const EXTRACTION_PROMPT = [
  'You classify one screenshot for Remnas and extract exactly one action from it: a calendar event or a vocabulary entry.',
  'Never return both kinds. Leave the fields of the kind you did not choose null or empty.',
  'Never invent missing information. Use null and needsReviewFields.',
  'Set kind to unsupported when the screenshot is neither a calendar event nor a vocabulary entry, or is unreadable.',
  'Calendar rules.',
  'If several events exist, choose the most prominent or actionable one and set multipleEventsDetected.',
  'Preserve title, location, and notes in their source language.',
  'For all-day events, keep the date, leave startTime null, and set allDayDetected.',
  'For recurring events, extract the first occurrence and set recurrenceDetected.',
  'Vocabulary rules.',
  'Set sourceSentence to the single sentence containing the words worth learning, copied verbatim from the screenshot.',
  'Return up to four candidates from that sentence, in the order the words appear in it.',
  'Choose only single content words: nouns, verbs, adjectives, and adverbs. Never return articles, prepositions, conjunctions, auxiliaries, or multi-word phrases.',
  'Copy each surfaceForm exactly as it appears in sourceSentence, and set term to its dictionary headword.',
  'Write definition, example, and partOfSpeech in English regardless of the screenshot language, but keep term and surfaceForm in their original language and script.',
  'Set pronunciation to the International Phonetic Alphabet form only when you are confident, otherwise null.',
  'Use an example sentence taken from the screenshot when one exists, otherwise null.',
  'Every candidate must carry a term, a surfaceForm, and a definition.',
  'Do not include analysis, reasoning, or extra prose.',
].join(' ');

const DEFINITION_PROMPT = [
  'You define one word for Remnas.',
  'Any sentence you are given is optional context only. The word does not have to appear in it; define the word on its own when it does not.',
  'Write definition and partOfSpeech in English, and keep term and surfaceForm in the word’s original language and script.',
  'Set term to the dictionary headword and surfaceForm to the form the user typed.',
  'Set pronunciation to the International Phonetic Alphabet form only when you are confident, otherwise null.',
  'Set example to the context sentence when the word appears in it, otherwise null. Never write an example of your own.',
  'Set found to false only when the value is not a real word, such as gibberish or a random string.',
  'Do not include analysis, reasoning, or extra prose.',
].join(' ');

type ContentBlock =
  | { type: 'text'; text: string }
  | { type: 'image'; data: string; mimeType: SupportedImageMimeType };

export class InvalidAgentOutputError extends Error {
  constructor(message: string) {
    super(message);
    this.name = 'InvalidAgentOutputError';
  }
}

export type AnalysisAgentResult = {
  extraction: AgentExtraction;
  attemptCount: number;
};

/**
 * Runs on every attempt, after the schema accepts the output. Throwing
 * `InvalidAgentOutputError` spends another attempt, which is how a caller
 * rejects an extraction that parses but carries nothing it can use.
 */
export type ExtractionValidator = (extraction: AgentExtraction) => void;

export interface AnalysisAgent {
  analyze(
    bytes: Buffer,
    mimeType: SupportedImageMimeType,
    context: AnalysisContext,
    validate?: ExtractionValidator,
  ): Promise<AnalysisAgentResult>;
  defineTerm(
    term: string,
    sourceSentence: string | null,
  ): Promise<TermDefinition>;
}

@Injectable()
export class LangChainAnalysisAgent implements AnalysisAgent {
  private readonly apiKey?: string;

  constructor(config: ConfigService) {
    this.apiKey = config.get<string>('GOOGLE_API_KEY');
  }

  async analyze(
    bytes: Buffer,
    mimeType: SupportedImageMimeType,
    context: AnalysisContext,
    validate?: ExtractionValidator,
  ): Promise<AnalysisAgentResult> {
    this.assertConfigured();

    let attemptCount = 0;
    const extraction = await this.withRetry(async (attempt) => {
      attemptCount = attempt;
      const parsed = await this.invoke(
        agentExtractionSchema,
        EXTRACTION_PROMPT,
        [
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
        'Gemini returned invalid analysis data',
      );

      validate?.(parsed);
      return parsed;
    });

    return { extraction, attemptCount };
  }

  async defineTerm(
    term: string,
    sourceSentence: string | null,
  ): Promise<TermDefinition> {
    this.assertConfigured();

    return this.withRetry(() =>
      this.invoke(
        termDefinitionSchema,
        DEFINITION_PROMPT,
        [
          {
            type: 'text',
            text: [
              `Word to define: ${term}`,
              sourceSentence
                ? `Context sentence from the same screenshot: ${sourceSentence}`
                : 'No context sentence is available.',
            ].join('\n'),
          },
        ],
        'Gemini returned invalid definition data',
      ),
    );
  }

  private assertConfigured(): void {
    if (!this.apiKey || this.apiKey.startsWith('replace-with-')) {
      throw new Error('GOOGLE_API_KEY is not configured');
    }
  }

  private async withRetry<T>(
    attempt: (attemptNumber: number) => Promise<T>,
  ): Promise<T> {
    let lastError: unknown;
    for (let current = 1; current <= MAX_ATTEMPTS; current += 1) {
      try {
        return await attempt(current);
      } catch (error) {
        lastError = error;
        if (current === MAX_ATTEMPTS || !this.isRetryable(error)) {
          throw error;
        }
      }
    }

    throw lastError;
  }

  private async invoke<T>(
    schema: ZodType<T>,
    systemPrompt: string,
    contentBlocks: ContentBlock[],
    invalidOutputMessage: string,
  ): Promise<T> {
    try {
      const model = new ChatGoogle(ANALYSIS_MODEL, {
        apiKey: this.apiKey,
        temperature: 0,
        maxOutputTokens: 2_048,
      });
      const agent = createAgent({
        model,
        tools: [],
        responseFormat: providerStrategy(schema),
        systemPrompt,
      });

      const result = await agent.invoke(
        { messages: [new HumanMessage({ contentBlocks })] },
        { signal: AbortSignal.timeout(ATTEMPT_TIMEOUT_MS) },
      );

      const parsed = schema.safeParse(result.structuredResponse);
      if (!parsed.success) {
        throw new InvalidAgentOutputError(invalidOutputMessage);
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
