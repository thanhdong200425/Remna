import {
  Injectable,
  Logger,
  type OnApplicationBootstrap,
} from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { HumanMessage } from '@langchain/core/messages';
import { ChatGoogle } from '@langchain/google';
import { createAgent, providerStrategy } from 'langchain';
import type { ZodType } from 'zod';
import {
  DEFAULT_GOOGLE_AI_MODEL,
  DEFAULT_CLAUDE_AI_MODEL,
} from '../config/environment';
import {
  AiProviderHttpError,
  type AiProvider,
  AiRefusalError,
  type ContentBlock,
  InvalidAgentOutputError,
} from './ai-provider';
import { invokeClaude } from './claude-analysis.provider';
export { InvalidAgentOutputError } from './ai-provider';
import {
  type TermDefinition,
  termDefinitionSchema,
} from '../vocabulary/vocabulary.schemas';
import {
  type AgentExtraction,
  type AnalysisContext,
  agentExtractionSchema,
  dropUnknownReviewFields,
} from './analysis.schemas';
import type { AppLanguage } from '../common/language';
import type { SupportedImageMimeType } from './image-storage.service';
import type { WireKind } from './kind-handler';

const ATTEMPT_TIMEOUT_MS = 60_000;
const MAX_ATTEMPTS = 2;
/**
 * The wait before a second try on the same provider after a 429, a 5xx, a
 * network error or a timeout. A provider that is busy now is often still busy
 * a moment later. A switch to the other provider does not wait.
 */
export const SAME_PROVIDER_RETRY_DELAY_MS = 1_500;

/** The longest time one `analyze` or `analyzeAs` call can take. */
export const MAX_AGENT_MS =
  MAX_ATTEMPTS * ATTEMPT_TIMEOUT_MS + SAME_PROVIDER_RETRY_DELAY_MS;

const EXTRACTION_PROMPT = [
  'You classify one screenshot for Remnas and extract exactly one action from it: a calendar event, a vocabulary entry, a place, a contact, a task, a reminder, or a note.',
  'Never return more than one kind. Leave the fields of the kinds you did not choose null or empty.',
  'Never invent missing information. Use null and needsReviewFields.',
  'Choose a note only when none of the six other kinds fits and the screenshot has text worth keeping, such as a recipe, a list, a quote, an article, code, a link, or a receipt.',
  'Set kind to unsupported when the screenshot has no text worth keeping, such as a photo, a game, or a screen with only the controls of an app, or when it is unreadable.',
  'An invitation or a notice with a date for something to attend is a calendar event, also when it names a venue.',
  'A business card, a profile, or a signature of a person or a business is a contact, also when it shows an address.',
  'Something the user must do at an exact time, or a text that asks to be reminded, is a reminder.',
  'Something the user must do with only a deadline date or with no date, such as a to-do item or a request in a message, is a task.',
  'Something to attend, such as a meeting, a class, or a concert, is a calendar event and not a task or a reminder.',
  'A text that names a venue that a map can find, such as a cafe, a restaurant, a shop, or a hotel, and says something about it is a place and not a note.',
  'Set alternativeKinds to the other supported kinds that the screenshot also clearly contains, and leave it empty when there is none.',
  'List vocabulary as an alternative only when the screenshot shows language-learning content or a sentence with an uncommon word.',
  'List place as an alternative only when the screenshot gives a street address or names a venue that a map can find, such as a cafe or a concert hall. A room or a floor is not a place.',
  'List contact as an alternative only when the screenshot gives a phone number or an email address.',
  'List task as an alternative only when the screenshot gives a clear to-do item or a deadline for the reader, such as "Submit the form by Friday". Something the writer promises to do is not a task for the reader.',
  'List reminder as an alternative only when the screenshot gives a date and a time for something the user must do. An event to attend is not a reminder.',
  'Never list note as an alternative.',
  'Language rules.',
  'The context gives an output language.',
  'Write the text you compose yourself in the output language: the titles of tasks and reminders, a noteTitle you invent, definition, and unsupportedMessage.',
  // The app shows partOfSpeech as fixed chips and translates their labels, so the value stays English.
  'Write partOfSpeech in English in every output language, as one of noun, verb, adjective, or adverb.',
  'Copy the text that the screenshot shows as it is, without translating it: names, addresses, event titles, locations and notes, contact fields, noteText, sourceSentence, example, term, and surfaceForm.',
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
  'Write definition in the output language. Write partOfSpeech in English in every output language, as one of noun, verb, adjective, or adverb. Keep term, surfaceForm, and example in their original language and script.',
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
  'Set title to a short action in the output language, such as "Send the report".',
  'Set dueDate to the deadline date and dueTime to the deadline time, each only when the screenshot gives it. Use null for the one it does not give.',
  'Set note to one short line from the screenshot with useful detail, otherwise null.',
  'Every task must carry a title.',
  'Reminder rules.',
  'Return each reminder in reminders, the most important one first, at most five.',
  'Set title to a short action in the output language, such as "Call mom".',
  'Set date and time to the moment the user must act. Use null for the one the screenshot does not give.',
  'Set note to one short line from the screenshot with useful detail, otherwise null.',
  'Every reminder must carry a title.',
  'Note rules.',
  'Set noteText to the text of the content, copied exactly from the screenshot in reading order. Keep the line breaks. Do not translate, correct, or shorten it.',
  'Leave out the parts of the app around the content: the status bar, the title bar with the name of the app, menus, buttons, tab names, and ads.',
  'Copy at most about 3,000 characters. When the screenshot has more text, copy the first part and stop at the end of a line.',
  'Set noteTitle to the heading of the content when it has one. Otherwise write a short title in the output language that says what the text is about. Keep it under 60 characters. The title bar at the top names the app: do not use it as noteTitle.',
  'Set noteLinks to every web link of the content, at most five: each link that starts with "http://" or "https://", and each web address with no scheme, such as "example.org/page". Copy each one exactly. Leave out only a link that is cut off, such as one that ends with "…".',
  'Every note must carry a noteText or a link.',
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
  note: 'a note',
};

/**
 * What "the screenshot holds that kind" means, for a kind where the rules of
 * the open prompt do not say it.
 *
 * A note is the last choice of the open prompt. So for an invitation the model
 * read "this is an event" as "this holds no note", and a switch to a note
 * answered "nothing found". The user who picks "Note" wants the words of the
 * screenshot, whatever else it holds.
 */
const FORCED_KIND_MEANING: Partial<Record<WireKind, string>> = {
  note: 'For this request every screenshot with readable text holds a note, also when the text is an invitation, a contact, a place, a task, or a reminder: the note is that text, copied by the note rules.',
};

/** The prompt for a kind the user picked. The rules of that kind stay the same. */
function forcedKindPrompt(kind: WireKind): string {
  return [
    // Said first and last. With seven kinds the prompt is long, and the model
    // followed the rules that choose a kind when the request came only last.
    `The user asked for ${KIND_LABEL[kind]}.`,
    EXTRACTION_PROMPT,
    `The user asked for ${KIND_LABEL[kind]}. Extract that kind only.`,
    `This request overrides the rules above that choose one kind over another: when the screenshot holds ${KIND_LABEL[kind]}, set kind to ${kind}, also when another kind fits the screenshot better.`,
    ...(FORCED_KIND_MEANING[kind] ? [FORCED_KIND_MEANING[kind]] : []),
    `Set kind to unsupported when the screenshot does not hold ${KIND_LABEL[kind]}.`,
    'Leave alternativeKinds empty.',
  ].join(' ');
}

/** How the user message names the output language. */
const LANGUAGE_NAME: Record<AppLanguage, string> = {
  en: 'English',
  vi: 'Vietnamese',
};

const DEFINITION_PROMPT = [
  'You define one word for Remnas.',
  'Any sentence you are given is optional context only. The word does not have to appear in it; define the word on its own when it does not.',
  'Write definition in the output language that the request gives. Write partOfSpeech in English in every output language, as one of noun, verb, adjective, or adverb. Keep term, surfaceForm, and example in the word’s original language and script.',
  'Set term to the dictionary headword and surfaceForm to the form the user typed.',
  'Set pronunciation to the International Phonetic Alphabet form only when you are confident, otherwise null.',
  'Set example to the context sentence when the word appears in it, otherwise null. Never write an example of your own.',
  'Set found to false only when the value is not a real word, such as gibberish or a random string.',
  'Do not include analysis, reasoning, or extra prose.',
].join(' ');

export type AnalysisAgentResult = {
  extraction: AgentExtraction;
  attemptCount: number;
  /** Request-scoped model, including when the fallback provider answered. */
  model: string;
};

/**
 * Runs on every attempt, after the schema accepts the output. Throwing
 * `InvalidAgentOutputError` spends another attempt, which is how a caller
 * rejects an extraction that parses but carries nothing it can use.
 */
export type ExtractionValidator = (extraction: AgentExtraction) => void;

export interface AnalysisAgent {
  /** The configured primary model. The result carries the model that answered. */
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
  /** `language` is the language of the definition. Missing means English. */
  defineTerm(
    term: string,
    sourceSentence: string | null,
    language?: AppLanguage,
  ): Promise<TermDefinition>;
}

@Injectable()
export class LangChainAnalysisAgent
  implements AnalysisAgent, OnApplicationBootstrap
{
  private readonly logger = new Logger(LangChainAnalysisAgent.name);
  readonly model: string;
  private readonly primary: AiProvider;
  private readonly fallbackEnabled: boolean;
  private readonly providers: Record<
    AiProvider,
    { model: string; apiKey?: string }
  >;

  constructor(config: ConfigService) {
    this.primary = config.get<AiProvider>('AI_PROVIDER') ?? 'gemini';
    this.fallbackEnabled = config.get<boolean>('AI_FALLBACK_ENABLED') ?? true;
    this.providers = {
      gemini: {
        apiKey: config.get<string>('GOOGLE_API_KEY'),
        model: config.get<string>('GOOGLE_AI_MODEL') ?? DEFAULT_GOOGLE_AI_MODEL,
      },
      claude: {
        apiKey: config.get<string>('CLAUDE_API_KEY'),
        model: config.get<string>('CLAUDE_AI_MODEL') ?? DEFAULT_CLAUDE_AI_MODEL,
      },
    };
    this.model = this.providers[this.primary].model;
  }

  /** One line at start, so a deploy shows which provider answers. Never a key. */
  onApplicationBootstrap(): void {
    if (this.configured(this.primary)) this.logger.log(this.providerSummary());
    else this.logger.warn(this.providerSummary());
  }

  /**
   * For example "AI provider: claude (claude-haiku-5-5), fallback: gemini
   * (gemini-3.5-flash-lite)". Names and models only.
   */
  providerSummary(): string {
    const name = (provider: AiProvider) =>
      `${provider} (${this.providers[provider].model})`;
    const other: AiProvider = this.primary === 'gemini' ? 'claude' : 'gemini';
    const primary = this.configured(this.primary)
      ? `AI provider: ${name(this.primary)}`
      : `AI provider: ${name(this.primary)} has no API key, so every analysis fails`;
    const fallback = !this.fallbackEnabled
      ? 'off'
      : this.configured(other)
        ? name(other)
        : `off (${other} has no API key)`;
    return `${primary}, fallback: ${fallback}`;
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
    let attemptCount = 0;
    let model = this.model;
    const extraction = await this.withRetry(async (attempt, provider) => {
      attemptCount = attempt;
      model = this.providers[provider].model;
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
              `Output language: ${LANGUAGE_NAME[context.language]}`,
              'Resolve relative dates and omitted years against this context.',
              'If the screenshot omits a timezone, return null so the backend can use the device timezone.',
            ].join('\n'),
          },
        ],
        'AI returned invalid analysis data',
        provider,
        dropUnknownReviewFields,
      );

      validate?.(parsed);
      return parsed;
    });

    return { extraction, attemptCount, model };
  }

  async defineTerm(
    term: string,
    sourceSentence: string | null,
    language: AppLanguage = 'en',
  ): Promise<TermDefinition> {
    return this.withRetry((_attempt, provider) =>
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
              `Output language: ${LANGUAGE_NAME[language]}`,
            ].join('\n'),
          },
        ],
        'AI returned invalid definition data',
        provider,
      ),
    );
  }

  private configured(provider: AiProvider): boolean {
    const key = this.providers[provider].apiKey;
    return Boolean(key && !key.startsWith('replace-with-'));
  }

  private async withRetry<T>(
    attempt: (attemptNumber: number, provider: AiProvider) => Promise<T>,
  ): Promise<T> {
    let provider = this.primary;
    // Missing credentials are configuration errors, not exhausted provider quota.
    if (!this.configured(provider))
      throw new Error('Primary AI provider is not configured');
    for (let current = 1; ; current++) {
      try {
        return await attempt(current, provider);
      } catch (error) {
        if (current === MAX_ATTEMPTS) throw error;
        const other: AiProvider = provider === 'gemini' ? 'claude' : 'gemini';
        // A refusal can switch too: the other provider may answer the same
        // screenshot. Without a fallback it is tried again like invalid output.
        const refused = error instanceof AiRefusalError;
        if (
          (refused || this.isUnavailable(error)) &&
          this.fallbackEnabled &&
          this.configured(other)
        ) {
          console.warn({
            aiFallback: true,
            from: provider,
            to: other,
            reason: refused ? 'refusal' : 'unavailable',
            status: this.statusOf(error),
          });
          provider = other;
        } else if (!this.isRetryable(error)) {
          throw error;
        } else if (this.isUnavailable(error)) {
          await this.wait(SAME_PROVIDER_RETRY_DELAY_MS);
        }
      }
    }
  }

  /** A method, so tests can skip the wait. */
  protected wait(ms: number): Promise<void> {
    return new Promise((resolve) => setTimeout(resolve, ms));
  }

  private async invoke<T>(
    schema: ZodType<T>,
    systemPrompt: string,
    contentBlocks: ContentBlock[],
    invalidOutputMessage: string,
    provider: AiProvider,
    /**
     * Claude only. Gemini's JSON schema output is limited to the schema while
     * the model writes it, so its answer never needs this.
     */
    prepare?: (raw: unknown) => unknown,
  ): Promise<T> {
    const settings = this.providers[provider];
    try {
      if (provider === 'claude') {
        return await invokeClaude({
          apiKey: settings.apiKey!,
          model: settings.model,
          schema,
          systemPrompt,
          contentBlocks,
          signal: AbortSignal.timeout(ATTEMPT_TIMEOUT_MS),
          prepare,
        });
      }
      const model = new ChatGoogle(settings.model, {
        apiKey: settings.apiKey,
        // The outer loop owns all attempts, across both providers.
        maxRetries: 0,
        temperature: 0,
        // A note copies the text of the screenshot: up to about 3,000
        // characters, which is more than the fields of every other kind.
        maxOutputTokens: 4_096,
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

      this.logTokens(result.messages, settings.model);

      const parsed = schema.safeParse(result.structuredResponse);
      if (!parsed.success) {
        throw new InvalidAgentOutputError(invalidOutputMessage);
      }
      return parsed.data;
    } catch (error) {
      // Never log provider messages: even validation/request errors can contain
      // screenshot text, the prompt or credentials. Only fixed metadata is safe.
      console.error({
        aiProvider: provider,
        agentError:
          error instanceof AiRefusalError
            ? 'AiRefusalError'
            : error instanceof InvalidAgentOutputError
              ? 'InvalidAgentOutputError'
              : 'AiProviderError',
        status: this.statusOf(error),
      });
      throw error;
    }
  }

  /**
   * The token counts of one model call, to measure the real cost of a scan.
   * Numbers only: nothing the model read or wrote.
   */
  private logTokens(messages: readonly unknown[], model: string): void {
    const usage = (
      messages.at(-1) as
        | { usage_metadata?: { input_tokens?: number; output_tokens?: number } }
        | undefined
    )?.usage_metadata;
    if (!usage) return;
    console.log({
      aiProvider: 'gemini',
      aiUsage: model,
      inputTokens: usage.input_tokens,
      outputTokens: usage.output_tokens,
    });
  }

  private isRetryable(error: unknown): boolean {
    return (
      error instanceof InvalidAgentOutputError || this.isUnavailable(error)
    );
  }

  private isUnavailable(error: unknown): boolean {
    if (error instanceof InvalidAgentOutputError) return false;
    if (error instanceof AiProviderHttpError && error.creditExhausted)
      return true;
    if (error instanceof TypeError || this.isAbortError(error)) return true;
    const status = this.statusOf(error);
    return (
      status === 402 ||
      status === 408 ||
      status === 429 ||
      (status !== null && status >= 500 && status < 600)
    );
  }

  private statusOf(error: unknown): number | null {
    return this.readStatus(error) ?? this.readStatusCode(error);
  }

  private isAbortError(error: unknown): boolean {
    // Native DOMException and SDK errors may cross VM/realm boundaries.
    if (!error || typeof error !== 'object' || !('name' in error)) return false;
    return (
      typeof error.name === 'string' &&
      [
        'AbortError',
        'TimeoutError',
        'APIConnectionError',
        'APIConnectionTimeoutError',
        'APIUserAbortError',
      ].includes(error.name)
    );
  }

  /** `RequestError` of `@langchain/google` names its HTTP status `statusCode`. Used for fallback classification and logs. */
  private readStatusCode(error: unknown): number | null {
    if (!error || typeof error !== 'object' || !('statusCode' in error)) {
      return null;
    }
    const status = (error as { statusCode?: unknown }).statusCode;
    return typeof status === 'number' ? status : null;
  }

  private readStatus(error: unknown): number | null {
    if (!error || typeof error !== 'object' || !('status' in error)) {
      return null;
    }
    const status = (error as { status?: unknown }).status;
    return typeof status === 'number' ? status : null;
  }
}
