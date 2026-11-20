import { Logger } from '@nestjs/common';
import type { ConfigService } from '@nestjs/config';
import {
  InvalidAgentOutputError,
  LangChainAnalysisAgent,
  SAME_PROVIDER_RETRY_DELAY_MS,
} from './analysis-agent.service';
import { AiRefusalError } from './ai-provider';
import {
  type AgentExtraction,
  dropUnknownReviewFields,
} from './analysis.schemas';

const context = {
  now: '2026-09-01T12:00:00+07:00',
  timeZone: 'Asia/Ho_Chi_Minh',
  locale: 'en-VN',
  language: 'en' as const,
};

const extraction = { kind: 'vocabulary' } as unknown as AgentExtraction;

/**
 * Stands in for the model call so only the retry loop around it is exercised.
 * `invoke` is private, so the stub is installed as an own property. `wait` is
 * stubbed too, so a retry on the same provider does not wait in tests.
 */
function stubbedAgent(settings: Record<string, unknown> = {}): {
  agent: LangChainAnalysisAgent;
  invoke: jest.Mock<Promise<AgentExtraction>, unknown[]>;
  wait: jest.Mock<Promise<void>, [number]>;
} {
  const configuration: Record<string, unknown> = {
    GOOGLE_API_KEY: 'test-key',
    ...settings,
  };
  const agent = new LangChainAnalysisAgent({
    get: (key: string) => configuration[key],
  } as unknown as ConfigService);
  const invoke = jest
    .fn<Promise<AgentExtraction>, unknown[]>()
    .mockResolvedValue(extraction);
  const wait = jest.fn<Promise<void>, [number]>().mockResolvedValue(undefined);
  Object.assign(agent, { invoke, wait });
  return { agent, invoke, wait };
}

function analyze(
  agent: LangChainAnalysisAgent,
  validate: (value: AgentExtraction) => void,
): Promise<{ extraction: AgentExtraction; attemptCount: number }> {
  return agent.analyze(Buffer.from('img'), 'image/png', context, validate);
}

describe(LangChainAnalysisAgent.name, () => {
  it('takes the model from GOOGLE_AI_MODEL, and has a default without it', () => {
    const configured = new LangChainAnalysisAgent({
      get: (key: string) =>
        key === 'GOOGLE_AI_MODEL' ? 'gemini-3.5-pro' : undefined,
    } as unknown as ConfigService);
    const bare = new LangChainAnalysisAgent({
      get: () => undefined,
    } as unknown as ConfigService);

    expect(configured.model).toBe('gemini-3.5-pro');
    expect(bare.model).toBe('gemini-3.5-flash-lite');
  });

  // Output that parses can still be unusable, and the caller is the only one
  // who knows that. Rejecting it has to buy an attempt, not fail the request.
  it('spends another attempt when the caller rejects an extraction', async () => {
    const { agent, invoke } = stubbedAgent();
    const validate = jest.fn().mockImplementationOnce(() => {
      throw new InvalidAgentOutputError('nothing usable');
    });

    await expect(analyze(agent, validate)).resolves.toEqual({
      extraction,
      model: agent.model,
      attemptCount: 2,
    });
    expect(invoke).toHaveBeenCalledTimes(2);
    expect(validate).toHaveBeenCalledTimes(2);
  });

  it('gives up once the attempts run out', async () => {
    const { agent, invoke } = stubbedAgent();
    const validate = jest.fn().mockImplementation(() => {
      throw new InvalidAgentOutputError('nothing usable');
    });

    await expect(analyze(agent, validate)).rejects.toBeInstanceOf(
      InvalidAgentOutputError,
    );
    expect(invoke).toHaveBeenCalledTimes(2);
  });

  it('accepts the first extraction when the caller can use it', async () => {
    const { agent, invoke } = stubbedAgent();

    await expect(analyze(agent, jest.fn())).resolves.toEqual({
      extraction,
      model: agent.model,
      attemptCount: 1,
    });
    expect(invoke).toHaveBeenCalledTimes(1);
  });

  // `invoke(schema, systemPrompt, content, message)`: the prompt is the second
  // argument.
  it('names the asked kind in the prompt of a forced extraction', async () => {
    const { agent, invoke } = stubbedAgent();

    await agent.analyzeAs(
      'vocabulary',
      Buffer.from('img'),
      'image/png',
      context,
    );
    await agent.analyze(Buffer.from('img'), 'image/png', context);

    const forced = String(invoke.mock.calls[0][1]);
    const open = String(invoke.mock.calls[1][1]);
    expect(forced).toContain('The user asked for a vocabulary entry.');
    expect(forced).toContain(open);
    expect(open).not.toContain('The user asked for');
  });

  // `invoke(schema, systemPrompt, content, ...)`: the user message is the
  // text block of the third argument.
  function userText(call: unknown[]): string {
    const blocks = call[2] as { type: string; text?: string }[];
    return blocks.find((block) => block.type === 'text')?.text ?? '';
  }

  it('tells the model the output language, English by default', async () => {
    const { agent, invoke } = stubbedAgent();

    await agent.analyze(Buffer.from('img'), 'image/png', context);
    await agent.analyze(Buffer.from('img'), 'image/png', {
      ...context,
      language: 'vi',
    });
    await agent.analyzeAs('task', Buffer.from('img'), 'image/png', {
      ...context,
      language: 'vi',
    });

    expect(userText(invoke.mock.calls[0])).toContain(
      'Output language: English',
    );
    expect(userText(invoke.mock.calls[1])).toContain(
      'Output language: Vietnamese',
    );
    expect(userText(invoke.mock.calls[2])).toContain(
      'Output language: Vietnamese',
    );
    // The locale stays: dates still need it.
    expect(userText(invoke.mock.calls[1])).toContain('Device locale: en-VN');
  });

  it('writes its own text in the output language and copies the screenshot text', async () => {
    const { agent, invoke } = stubbedAgent();

    await agent.analyze(Buffer.from('img'), 'image/png', context);
    await agent.defineTerm('hello', null);

    const prompts = invoke.mock.calls.map((call) => String(call[1]));
    for (const prompt of prompts) {
      expect(prompt).not.toContain('in English regardless');
      expect(prompt).not.toContain(
        'Write definition and partOfSpeech in English',
      );
      expect(prompt).toContain('Write definition in the output language');
      // The app translates the labels of its fixed part-of-speech chips.
      expect(prompt).toContain(
        'Write partOfSpeech in English in every output language, as one of noun, verb, adjective, or adverb.',
      );
    }
    const extraction = prompts[0];
    expect(extraction).toContain('Language rules.');
    expect(extraction).not.toContain('short action in the source language');
    expect(extraction).toContain(
      'Set title to a short action in the output language, such as "Send the report".',
    );
    expect(extraction).toContain(
      'Otherwise write a short title in the output language',
    );
    // An event keeps the words of the screenshot.
    expect(extraction).toContain(
      'Preserve title, location, and notes in their source language.',
    );
  });

  it('tells the model the language of a word definition', async () => {
    const { agent, invoke } = stubbedAgent();

    await agent.defineTerm('hello', 'Hello there.');
    await agent.defineTerm('hello', null, 'vi');

    expect(userText(invoke.mock.calls[0])).toContain(
      'Output language: English',
    );
    expect(userText(invoke.mock.calls[1])).toContain(
      'Output language: Vietnamese',
    );
  });

  it('names a place and a contact in the prompt of a forced extraction', async () => {
    const { agent, invoke } = stubbedAgent();

    await agent.analyzeAs('place', Buffer.from('img'), 'image/png', context);
    await agent.analyzeAs('contact', Buffer.from('img'), 'image/png', context);

    expect(String(invoke.mock.calls[0][1])).toContain(
      'The user asked for a place.',
    );
    expect(String(invoke.mock.calls[1][1])).toContain(
      'Set kind to unsupported when the screenshot does not hold a contact.',
    );
  });

  // The rules that pick an event first must not win over the kind the user
  // asked for. Without this line the model answered "calendar" for a place.
  it('lets the asked kind win over the rules that choose a kind', async () => {
    const { agent, invoke } = stubbedAgent();

    await agent.analyzeAs('reminder', Buffer.from('img'), 'image/png', context);

    const forced = String(invoke.mock.calls[0][1]);
    expect(forced).toContain('The user asked for a reminder.');
    expect(forced).toContain(
      'set kind to reminder, also when another kind fits',
    );
  });

  // A note is the last choice of the open prompt, so every screenshot that
  // gave a kind before step 5 still gives that kind. A forced extraction must
  // still make a note from a screenshot that holds another kind.
  it('keeps a note the last choice, and names it in a forced extraction', async () => {
    const { agent, invoke } = stubbedAgent();

    await agent.analyze(Buffer.from('img'), 'image/png', context);
    await agent.analyzeAs('note', Buffer.from('img'), 'image/png', context);

    const open = String(invoke.mock.calls[0][1]);
    expect(open).toContain(
      'Choose a note only when none of the six other kinds fits',
    );
    expect(open).toContain('Never list note as an alternative.');
    expect(open).toContain('copied exactly from the screenshot');

    const forced = String(invoke.mock.calls[1][1]);
    expect(forced).toContain('The user asked for a note.');
    expect(forced).toContain('set kind to note, also when another kind fits');
  });

  // Measured with `yarn eval:kinds` after the note rules made the prompt
  // longer: with the request only in the last lines, a switch to a place
  // answered "calendar" in 4 of 13 cases. With the request also in the first
  // line, it answered a place in all of them.
  it('says the asked kind first and last in a forced extraction', async () => {
    const { agent, invoke } = stubbedAgent();

    await agent.analyzeAs('place', Buffer.from('img'), 'image/png', context);

    const forced = String(invoke.mock.calls[0][1]);
    expect(forced.startsWith('The user asked for a place.')).toBe(true);
    expect(forced.split('The user asked for a place.')).toHaveLength(3);
    expect(forced.trimEnd().endsWith('Leave alternativeKinds empty.')).toBe(
      true,
    );
  });

  // Found on a phone on 2026-10-13: an invitation is an event, so the model
  // said it holds no note, and a switch to "Note" answered "nothing found".
  it('says that every screenshot with text holds a note, only when a note is asked for', async () => {
    const { agent, invoke } = stubbedAgent();

    await agent.analyzeAs('note', Buffer.from('img'), 'image/png', context);
    await agent.analyzeAs('place', Buffer.from('img'), 'image/png', context);
    await agent.analyze(Buffer.from('img'), 'image/png', context);

    const meaning = 'every screenshot with readable text holds a note';
    expect(String(invoke.mock.calls[0][1])).toContain(meaning);
    expect(String(invoke.mock.calls[1][1])).not.toContain(meaning);
    expect(String(invoke.mock.calls[2][1])).not.toContain(meaning);
  });

  // Before step 5 a text about a cafe could only be a place. With the note
  // kind the model chose a note for it, until this rule said which one wins.
  it('tells the model that a text about a venue is a place and not a note', async () => {
    const { agent, invoke } = stubbedAgent();

    await agent.analyze(Buffer.from('img'), 'image/png', context);

    expect(String(invoke.mock.calls[0][1])).toContain(
      'says something about it is a place and not a note',
    );
  });

  it('gives a forced extraction the same retry loop', async () => {
    const { agent, invoke } = stubbedAgent();
    const validate = jest.fn().mockImplementationOnce(() => {
      throw new InvalidAgentOutputError('nothing usable');
    });

    await expect(
      agent.analyzeAs(
        'vocabulary',
        Buffer.from('img'),
        'image/png',
        context,
        validate,
      ),
    ).resolves.toEqual({ extraction, attemptCount: 2, model: agent.model });
    expect(invoke).toHaveBeenCalledTimes(2);
  });
});

describe('AI provider selection and fallback', () => {
  beforeEach(() => {
    jest.spyOn(console, 'warn').mockImplementation(() => undefined);
  });
  afterEach(() => {
    jest.restoreAllMocks();
  });

  const both = {
    GOOGLE_API_KEY: 'google-test-key',
    CLAUDE_API_KEY: 'claude-test-key',
  };
  const kinds = [
    ['gemini', 'claude'],
    ['claude', 'gemini'],
  ] as const;

  it.each(kinds)(
    'uses %s as primary and leaves %s idle on success',
    async (primary) => {
      const { agent, invoke } = stubbedAgent({ ...both, AI_PROVIDER: primary });
      const result = await agent.analyze(
        Buffer.from('img'),
        'image/png',
        context,
      );
      expect(invoke).toHaveBeenCalledTimes(1);
      expect(invoke.mock.calls[0][4]).toBe(primary);
      expect(result.model).toBe(
        primary === 'claude' ? 'claude-haiku-5-5' : 'gemini-3.5-flash-lite',
      );
    },
  );

  it.each(kinds)(
    'falls back from %s to %s on a rate limit and records the answering model',
    async (primary, secondary) => {
      const { agent, invoke } = stubbedAgent({ ...both, AI_PROVIDER: primary });
      invoke.mockRejectedValueOnce({ statusCode: 429 });
      const result = await agent.analyze(
        Buffer.from('img'),
        'image/png',
        context,
      );
      expect(invoke.mock.calls.map((call) => call[4])).toEqual([
        primary,
        secondary,
      ]);
      expect(result).toMatchObject({
        attemptCount: 2,
        model:
          secondary === 'claude' ? 'claude-haiku-5-5' : 'gemini-3.5-flash-lite',
      });
    },
  );

  it.each([
    { status: 402 },
    { status: 408 },
    { status: 503 },
    { status: 529 },
    new DOMException('timed out', 'TimeoutError'),
    new TypeError('fetch failed'),
    Object.assign(new Error('connection'), { name: 'APIConnectionError' }),
    Object.assign(new Error('timeout'), { name: 'APIConnectionTimeoutError' }),
  ])('falls back on provider unavailability: %p', async (error) => {
    const { agent, invoke } = stubbedAgent(both);
    invoke.mockRejectedValueOnce(error);
    await agent.analyze(Buffer.from('img'), 'image/png', context);
    expect(invoke.mock.calls.map((call) => call[4])).toEqual([
      'gemini',
      'claude',
    ]);
  });

  it.each([400, 401, 403, 404, 413])(
    'does not retry or fallback on HTTP %i',
    async (status) => {
      const { agent, invoke } = stubbedAgent(both);
      const error = { status };
      invoke.mockRejectedValue(error);
      await expect(
        agent.analyze(Buffer.from('img'), 'image/png', context),
      ).rejects.toEqual(error);
      expect(invoke).toHaveBeenCalledTimes(1);
    },
  );

  it('passes the review-field repair for an analysis, not for a word lookup', async () => {
    const { agent, invoke } = stubbedAgent({ ...both, AI_PROVIDER: 'claude' });
    await agent.analyze(Buffer.from('img'), 'image/png', context);
    await agent.defineTerm('hello', null);
    expect(invoke.mock.calls[0][5]).toBe(dropUnknownReviewFields);
    expect(invoke.mock.calls[1][5]).toBeUndefined();
  });

  it('waits before a second try on the same provider, not before a switch', async () => {
    const alone = stubbedAgent({ ...both, AI_FALLBACK_ENABLED: false });
    alone.invoke.mockRejectedValueOnce({ status: 503 });
    await alone.agent.analyze(Buffer.from('img'), 'image/png', context);
    expect(alone.wait).toHaveBeenCalledTimes(1);
    expect(alone.wait).toHaveBeenCalledWith(SAME_PROVIDER_RETRY_DELAY_MS);

    const switching = stubbedAgent(both);
    switching.invoke.mockRejectedValueOnce({ status: 503 });
    await switching.agent.analyze(Buffer.from('img'), 'image/png', context);
    expect(switching.wait).not.toHaveBeenCalled();

    // Waiting does not change the answer of a model, so invalid output does not wait.
    const invalid = stubbedAgent(both);
    invalid.invoke.mockRejectedValueOnce(new InvalidAgentOutputError('bad'));
    await invalid.agent.analyze(Buffer.from('img'), 'image/png', context);
    expect(invalid.wait).not.toHaveBeenCalled();
  });

  it('switches to the other provider when Claude refuses', async () => {
    const { agent, invoke } = stubbedAgent({ ...both, AI_PROVIDER: 'claude' });
    invoke.mockRejectedValueOnce(new AiRefusalError());
    const result = await agent.analyze(
      Buffer.from('img'),
      'image/png',
      context,
    );
    expect(invoke.mock.calls.map((call) => call[4])).toEqual([
      'claude',
      'gemini',
    ]);
    expect(result).toMatchObject({
      attemptCount: 2,
      model: 'gemini-3.5-flash-lite',
    });
  });

  it('tries a refusal again on the same provider without a fallback', async () => {
    const { agent, invoke, wait } = stubbedAgent({
      ...both,
      AI_PROVIDER: 'claude',
      AI_FALLBACK_ENABLED: false,
    });
    invoke.mockRejectedValueOnce(new AiRefusalError());
    await agent.analyze(Buffer.from('img'), 'image/png', context);
    expect(invoke.mock.calls.map((call) => call[4])).toEqual([
      'claude',
      'claude',
    ]);
    expect(wait).not.toHaveBeenCalled();
  });

  it('retries invalid output on the same provider', async () => {
    const { agent, invoke } = stubbedAgent(both);
    invoke.mockRejectedValueOnce(new InvalidAgentOutputError('invalid'));
    await agent.analyze(Buffer.from('img'), 'image/png', context);
    expect(invoke.mock.calls.map((call) => call[4])).toEqual([
      'gemini',
      'gemini',
    ]);
  });

  it('does not fallback on an unsupported or unreadable extraction', async () => {
    const { agent, invoke } = stubbedAgent(both);
    invoke.mockResolvedValue({
      kind: 'unsupported',
      unsupportedReason: 'unreadable',
    } as AgentExtraction);
    await agent.analyze(Buffer.from('img'), 'image/png', context);
    expect(invoke).toHaveBeenCalledTimes(1);
  });

  it.each([
    { AI_FALLBACK_ENABLED: false },
    { CLAUDE_API_KEY: undefined },
    { CLAUDE_API_KEY: 'replace-with-key' },
  ])(
    'retries the primary when fallback is disabled or unconfigured: %p',
    async (settings) => {
      const { agent, invoke } = stubbedAgent({ ...both, ...settings });
      invoke.mockRejectedValueOnce({ status: 429 });
      await agent.analyze(Buffer.from('img'), 'image/png', context);
      expect(invoke.mock.calls.map((call) => call[4])).toEqual([
        'gemini',
        'gemini',
      ]);
    },
  );

  it('fails without contacting either provider when the primary key is missing', async () => {
    const { agent, invoke } = stubbedAgent({
      ...both,
      AI_PROVIDER: 'claude',
      CLAUDE_API_KEY: undefined,
    });
    await expect(
      agent.analyze(Buffer.from('img'), 'image/png', context),
    ).rejects.toThrow('not configured');
    expect(invoke).not.toHaveBeenCalled();
  });

  it('stops after two total attempts when both providers fail', async () => {
    const { agent, invoke } = stubbedAgent(both);
    invoke.mockRejectedValue({ status: 503 });
    await expect(
      agent.analyze(Buffer.from('img'), 'image/png', context),
    ).rejects.toEqual({ status: 503 });
    expect(invoke.mock.calls.map((call) => call[4])).toEqual([
      'gemini',
      'claude',
    ]);
  });

  it('also uses fallback for forced kinds and word definitions', async () => {
    const { agent, invoke } = stubbedAgent({ ...both, AI_PROVIDER: 'claude' });
    invoke.mockRejectedValueOnce({ status: 402 });
    await agent.analyzeAs('note', Buffer.from('img'), 'image/png', context);
    invoke.mockRejectedValueOnce({ status: 429 });
    await agent.defineTerm('hello', null);
    expect(invoke.mock.calls.map((call) => call[4])).toEqual([
      'claude',
      'gemini',
      'claude',
      'gemini',
    ]);
  });

  it('keeps model attribution isolated between concurrent requests', async () => {
    const { agent, invoke } = stubbedAgent(both);
    let reject!: (error: unknown) => void;
    invoke.mockImplementationOnce(
      () =>
        new Promise((_resolve, fail) => {
          reject = fail;
        }),
    );
    const fallback = agent.analyze(Buffer.from('img'), 'image/png', context);
    const primary = await agent.analyze(
      Buffer.from('img'),
      'image/png',
      context,
    );
    reject({ status: 429 });
    expect((await fallback).model).toBe('claude-haiku-5-5');
    expect(primary.model).toBe('gemini-3.5-flash-lite');
    expect(agent.model).toBe('gemini-3.5-flash-lite');
  });
});

describe('AI provider line at start', () => {
  const agentWith = (settings: Record<string, unknown>) =>
    new LangChainAnalysisAgent({
      get: (key: string) => settings[key],
    } as unknown as ConfigService);
  const both = {
    GOOGLE_API_KEY: 'google-secret-key',
    CLAUDE_API_KEY: 'claude-secret-key',
  };
  afterEach(() => {
    jest.restoreAllMocks();
  });

  it('names the primary and the fallback with their models, never a key', () => {
    const line = agentWith({
      ...both,
      AI_PROVIDER: 'claude',
    }).providerSummary();
    expect(line).toBe(
      'AI provider: claude (claude-haiku-5-5), fallback: gemini (gemini-3.5-flash-lite)',
    );
    expect(line).not.toContain('secret');
  });

  it('says when the fallback is off or has no key', () => {
    expect(
      agentWith({
        ...both,
        AI_PROVIDER: 'claude',
        AI_FALLBACK_ENABLED: false,
      }).providerSummary(),
    ).toBe('AI provider: claude (claude-haiku-5-5), fallback: off');
    expect(
      agentWith({
        AI_PROVIDER: 'claude',
        CLAUDE_API_KEY: 'claude-secret-key',
        GOOGLE_API_KEY: 'replace-with-a-key',
      }).providerSummary(),
    ).toBe(
      'AI provider: claude (claude-haiku-5-5), fallback: off (gemini has no API key)',
    );
  });

  it('logs the line at start, and warns when the primary has no key', () => {
    const log = jest.spyOn(Logger.prototype, 'log').mockImplementation();
    const warn = jest.spyOn(Logger.prototype, 'warn').mockImplementation();

    agentWith({ ...both, AI_PROVIDER: 'claude' }).onApplicationBootstrap();
    expect(log).toHaveBeenCalledWith(
      'AI provider: claude (claude-haiku-5-5), fallback: gemini (gemini-3.5-flash-lite)',
    );

    agentWith({
      AI_PROVIDER: 'claude',
      GOOGLE_API_KEY: 'google-secret-key',
    }).onApplicationBootstrap();
    expect(warn).toHaveBeenCalledWith(
      'AI provider: claude (claude-haiku-5-5) has no API key, so every analysis fails, fallback: gemini (gemini-3.5-flash-lite)',
    );
  });
});
