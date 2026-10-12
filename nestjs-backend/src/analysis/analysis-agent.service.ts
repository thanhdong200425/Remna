import { Injectable } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { HumanMessage } from '@langchain/core/messages';
import { ChatGoogle } from '@langchain/google';
import { createAgent, providerStrategy } from 'langchain';
import type { ZodType } from 'zod';
import { DEFAULT_GOOGLE_AI_MODEL } from '../config/environment';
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
import type { WireKind } from './kind-handler';

const ATTEMPT_TIMEOUT_MS = 60_000;
const MAX_ATTEMPTS = 2;

/** The longest time one `analyze` or `analyzeAs` call can take. */
export const MAX_AGENT_MS = MAX_ATTEMPTS * ATTEMPT_TIMEOUT_MS;

const EXTRACTION_PROMPT = [
  'You classify one screenshot for Remnas and extract exactly one action from it: a calendar event, a vocabulary entry, a place, a contact, a task, or a reminder.',
  'Never return more than one kind. Leave the fields of the kinds you did not choose null or empty.',
  'Never invent missing information. Use null and needsReviewFields.',
  'Set kind to unsupported when the screenshot holds none of these kinds, or is unreadable.',
  'An invitation or a notice with a date for something to attend is a calendar event, also when it names a venue.',
  'A business card, a profile, or a signature of a person or a business is a contact, also when it shows an address.',
  'Something the user must do at an exact time, or a text that asks to be reminded, is a reminder.',
  'Something the user must do with only a deadline date or with no date, such as a to-do item or a request in a message, is a task.',
  'Something to attend, such as a meeting, a class, or a concert, is a calendar event and not a task or a reminder.',
  'Set alternativeKinds to the other supported kinds that the screenshot also clearly contains, and leave it empty when there is none.',
  'List vocabulary as an alternative only when the screenshot shows language-learning content or a sentence with an uncommon word.',
  'List place as an alternative only when the screenshot gives a street address or names a venue that a map can find, such as a cafe or a concert hall. A room or a floor is not a place.',
  'List contact as an alternative only when the screenshot gives a phone number or an email address.',
  'List task as an alternative only when the screenshot gives a clear to-do item or a deadline for the reader, such as "Submit the form by Friday". Something the writer promises to do is not a task for the reader.',
  'List reminder as an alternative only when the screenshot gives a date and a time for something the user must do. An event to attend is not a reminder.',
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
  'When the screenshot presents one word as the word to learn, such as a dictionary entry, a flashcard, or a word of the day, return that word as the first candidate, also when no sentence contains it. Its surfaceForm is the word as the screenshot shows it.',
  'For such a word, set sourceSentence to a sentence from the screenshot that uses the word, and to null when there is none. A line that only explains the meaning of the word is not a source sentence, and its words are not candidates.',
  'Write definition, example, and partOfSpeech in English regardless of the screenshot language, but keep term and surfaceForm in their original language and script.',
  'Set pronunciation to the International Phonetic Alphabet form only when you are confident, otherwise null.',
  'Use an example sentence taken from the screenshot when one exists, otherwise null.',
  'Every candidate must carry a term, a surfaceForm, and a definition.',
  'Place rules.',
  'Return each place in places, the most prominent one first, at most five.',
  'Copy name and address from the screenshot in their source language. Use null for the one the screenshot does not give.',
  'Set note to one short line from the screenshot that says why the place is worth a visit, otherwise null.',
  'Every place must carry a name or an address.',
  'Contact rules.',
  'Return each contact in contacts, the most prominent one first, at most five.',
  'Set name to the name of the person, or of the business when no person is named.',
  'Copy phones and emails exactly as the screenshot shows them, at most three of each.',
  'Set company and jobTitle only when the screenshot shows them.',
  'Every contact must carry a name and at least one phone or email.',
  'Task rules.',
  'Return each task in tasks, the most important one first, at most five. A to-do list or a list of things to buy gives one task per item, also when the items are in one sentence.',
  'Set title to a short action in the source language, such as "Send the report".',
  'Set dueDate to the deadline date and dueTime to the deadline time, each only when the screenshot gives it. Use null for the one it does not give.',
  'Set note to one short line from the screenshot with useful detail, otherwise null.',
  'Every task must carry a title.',
  'Reminder rules.',
  'Return each reminder in reminders, the most important one first, at most five.',
  'Set title to a short action in the source language, such as "Call mom".',
  'Set date and time to the moment the user must act. Use null for the one the screenshot does not give.',
  'Set note to one short line from the screenshot with useful detail, otherwise null.',
  'Every reminder must carry a title.',
  'Do not include analysis, reasoning, or extra prose.',
].join(' ');

/** How the forced-kind prompt names each kind. */
const KIND_LABEL: Record<WireKind, string> = {
  calendar: 'a calendar event',
  vocabulary: 'a vocabulary entry',
  place: 'a place',
  contact: 'a contact',
  task: 'a task',
  reminder: 'a reminder',
};

/** The prompt for a kind the user picked. The rules of that kind stay the same. */
function forcedKindPrompt(kind: WireKind): string {
  return [
    EXTRACTION_PROMPT,
    `The user asked for ${KIND_LABEL[kind]}. Extract that kind only.`,
    `This request overrides the rules above that choose one kind over another: when the screenshot holds ${KIND_LABEL[kind]}, set kind to ${kind}, also when another kind fits the screenshot better.`,
    `Set kind to unsupported when the screenshot does not hold ${KIND_LABEL[kind]}.`,
    'Leave alternativeKinds empty.',
  ].join(' ');
}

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
  /** The id of the model that answers. Stored with every analysis. */
  readonly model: string;
  analyze(
    bytes: Buffer,
    mimeType: SupportedImageMimeType,
    context: AnalysisContext,
    validate?: ExtractionValidator,
  ): Promise<AnalysisAgentResult>;
  /**
   * The same extraction, for a kind the user picked. The answer has that kind,
   * or `unsupported` when the screenshot holds nothing of it.
   */
  analyzeAs(
    kind: WireKind,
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
  readonly model: string;
  private readonly apiKey?: string;

  constructor(config: ConfigService) {
    this.apiKey = config.get<string>('GOOGLE_API_KEY');
    this.model =
      config.get<string>('GOOGLE_AI_MODEL') ?? DEFAULT_GOOGLE_AI_MODEL;
  }

  analyze(
    bytes: Buffer,
    mimeType: SupportedImageMimeType,
    context: AnalysisContext,
    validate?: ExtractionValidator,
  ): Promise<AnalysisAgentResult> {
    return this.extract(EXTRACTION_PROMPT, bytes, mimeType, context, validate);
  }

  analyzeAs(
    kind: WireKind,
    bytes: Buffer,
    mimeType: SupportedImageMimeType,
    context: AnalysisContext,
    validate?: ExtractionValidator,
  ): Promise<AnalysisAgentResult> {
    return this.extract(
      forcedKindPrompt(kind),
      bytes,
      mimeType,
      context,
      validate,
    );
  }

  private async extract(
    systemPrompt: string,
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
        systemPrompt,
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
      const model = new ChatGoogle(this.model, {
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
