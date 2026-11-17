import sharp from 'sharp';
import { z } from 'zod';
import type { ConfigService } from '@nestjs/config';
import { LangChainAnalysisAgent } from './analysis-agent.service';
import {
  AiProviderHttpError,
  AiRefusalError,
  InvalidAgentOutputError,
} from './ai-provider';
import { invokeClaude } from './claude-analysis.provider';
import { agentExtractionSchema } from './analysis.schemas';

const schema = z.object({ value: z.string().min(1).max(10) });
function reply(output: unknown = { value: 'hello' }, stopReason = 'tool_use') {
  return new Response(
    JSON.stringify({
      id: 'msg_test',
      type: 'message',
      role: 'assistant',
      model: 'claude-haiku-5-5',
      content: [
        { type: 'tool_use', id: 'toolu_test', name: 'extract', input: output },
      ],
      stop_reason: stopReason,
      stop_sequence: null,
      usage: { input_tokens: 100, output_tokens: 20 },
    }),
    { status: 200, headers: { 'content-type': 'application/json' } },
  );
}
function failure(
  status: number,
  message: string,
  type = 'invalid_request_error',
) {
  return new Response(
    JSON.stringify({ type: 'error', error: { type, message } }),
    {
      status,
      headers: { 'content-type': 'application/json' },
    },
  );
}

describe('Claude through @langchain/anthropic', () => {
  const fetchMock = jest.fn<Promise<Response>, Parameters<typeof fetch>>();
  const originalFetch = global.fetch;
  beforeEach(() => {
    fetchMock.mockReset();
    global.fetch = fetchMock;
    jest.spyOn(console, 'log').mockImplementation(() => undefined);
    jest.spyOn(console, 'warn').mockImplementation(() => undefined);
    jest.spyOn(console, 'error').mockImplementation(() => undefined);
  });
  afterEach(() => {
    global.fetch = originalFetch;
    jest.restoreAllMocks();
  });
  const input = () => ({
    apiKey: 'synthetic-secret',
    model: 'claude-haiku-5-5',
    schema,
    systemPrompt: 'Extract synthetic fixture',
    contentBlocks: [{ type: 'text' as const, text: 'hello' }],
    signal: AbortSignal.timeout(60_000),
  });
  function requestBody() {
    const body = fetchMock.mock.calls[0][1]?.body;
    if (typeof body !== 'string') throw new Error('Expected a JSON request');
    return z
      .object({
        output_config: z.record(z.string(), z.unknown()),
        tools: z.array(
          z.object({
            name: z.string(),
            input_schema: z.record(z.string(), z.unknown()),
          }),
        ),
        messages: z.array(z.object({ content: z.array(z.unknown()) })),
      })
      .passthrough()
      .parse(JSON.parse(body));
  }

  it('forces one tool call with thinking off, low effort, explicit credentials and validates the answer', async () => {
    fetchMock.mockResolvedValue(reply());
    await expect(invokeClaude(input())).resolves.toEqual({ value: 'hello' });
    expect(fetchMock).toHaveBeenCalledTimes(1);
    const [url, options] = fetchMock.mock.calls[0];
    expect(url).toBe('https://api.anthropic.com/v1/messages');
    const headers = new Headers(options?.headers);
    expect(headers.get('x-api-key') ?? headers.get('authorization')).toContain(
      'synthetic-secret',
    );
    expect(options?.signal).toBeDefined();
    expect(requestBody()).toMatchObject({
      model: 'claude-haiku-5-5',
      max_tokens: 4096,
      output_config: { effort: 'low' },
      thinking: { type: 'disabled' },
      tool_choice: { type: 'tool', name: 'extract' },
      tools: [{ name: 'extract' }],
    });
    expect(requestBody().output_config).not.toHaveProperty('format');
    expect(requestBody()).not.toHaveProperty('temperature');
    expect(console.log).toHaveBeenCalledWith({
      aiProvider: 'claude',
      aiUsage: 'claude-haiku-5-5',
      inputTokens: 100,
      outputTokens: 20,
    });
  });

  it('enforces the original Zod schema locally on the tool input', async () => {
    fetchMock.mockResolvedValue(
      reply({ value: 'this value exceeds the limit' }),
    );
    await expect(invokeClaude(input())).rejects.toBeInstanceOf(
      InvalidAgentOutputError,
    );
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  // Native JSON schema output answers 400 above 16 nullable or union fields.
  it('sends the production extraction schema as tool input, not as native output', async () => {
    fetchMock.mockResolvedValue(reply({}));
    await expect(
      invokeClaude({ ...input(), schema: agentExtractionSchema }),
    ).rejects.toBeInstanceOf(InvalidAgentOutputError);
    const sent = JSON.stringify(requestBody().tools[0].input_schema);
    expect(sent.match(/"anyOf":|"type":\[/g)?.length).toBeGreaterThan(16);
    expect(sent).toContain('alternativeKinds');
    expect(sent).toContain('contacts');
    expect(requestBody().output_config).not.toHaveProperty('format');
  });

  it.each(['max_tokens', 'refusal', 'end_turn'])(
    'rejects %s responses instead of accepting a partial tool call',
    async (reason) => {
      fetchMock.mockResolvedValue(reply({ value: 'hello' }, reason));
      const error: unknown = await invokeClaude(input()).catch(
        (failure: unknown) => failure,
      );
      expect(error).toBeInstanceOf(InvalidAgentOutputError);
      // Only a refusal may switch to the other provider.
      expect(error instanceof AiRefusalError).toBe(reason === 'refusal');
    },
  );

  it('repairs the raw tool input with prepare before Zod validates it', async () => {
    const tagged = z.object({
      value: z.string(),
      tags: z.array(z.enum(['a'])),
    });
    fetchMock.mockResolvedValue(reply({ value: 'hello', tags: ['a', 'x'] }));
    await expect(
      invokeClaude({
        ...input(),
        schema: tagged,
        prepare: (raw) => ({ ...(raw as object), tags: ['a'] }),
      }),
    ).resolves.toEqual({ value: 'hello', tags: ['a'] });

    fetchMock.mockResolvedValue(reply({ value: 'hello', tags: ['a', 'x'] }));
    await expect(
      invokeClaude({ ...input(), schema: tagged }),
    ).rejects.toBeInstanceOf(InvalidAgentOutputError);
  });

  it('rejects malformed output without exposing its content', async () => {
    const body = (await reply().json()) as Record<string, unknown>;
    body.content = [
      { type: 'text', text: 'private screenshot text, not JSON' },
    ];
    fetchMock.mockResolvedValue(
      new Response(JSON.stringify(body), {
        headers: { 'content-type': 'application/json' },
      }),
    );
    await expect(invokeClaude(input())).rejects.toThrow(
      'AI returned invalid structured output',
    );
    expect(JSON.stringify((console.log as jest.Mock).mock.calls)).not.toContain(
      'private screenshot',
    );
  });

  it.each([2, 9_000])(
    'adapts images of height %i while preserving the stored original',
    async (height) => {
      const image = await sharp({
        create: { width: 2, height, channels: 3, background: '#fff' },
      })
        .png()
        .toBuffer();
      const original = Buffer.from(image);
      fetchMock.mockResolvedValue(reply());
      await invokeClaude({
        ...input(),
        contentBlocks: [
          {
            type: 'image',
            data: image.toString('base64'),
            mimeType: 'image/png',
          },
        ],
      });
      const messages = requestBody().messages as {
        content: { source: { data: string; media_type: string } }[];
      }[];
      const source = messages[0].content[0].source;
      const metadata = await sharp(
        Buffer.from(source.data, 'base64'),
      ).metadata();
      expect(metadata.height).toBeLessThanOrEqual(2576);
      expect(source.media_type).toBe(
        height > 8000 ? 'image/jpeg' : 'image/png',
      );
      expect(image).toEqual(original);
    },
  );

  it('normalizes the legacy insufficient-credit 400 without exposing the error body', async () => {
    fetchMock.mockResolvedValue(
      failure(
        400,
        'Your credit balance is too low to access the Anthropic API.',
      ),
    );
    await expect(invokeClaude(input())).rejects.toMatchObject({
      status: 400,
      creditExhausted: true,
    });
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  it('leaves ordinary 400 errors non-fallbackable', async () => {
    fetchMock.mockResolvedValue(failure(400, 'The request schema is invalid'));
    const error: unknown = await invokeClaude(input()).catch(
      (error: unknown) => error,
    );
    expect(error).not.toBeInstanceOf(AiProviderHttpError);
    expect(error).toHaveProperty('status', 400);
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  it('bounds SDK attempts and never logs request bodies or credentials on failure', async () => {
    fetchMock.mockImplementation(() =>
      Promise.resolve(
        failure(
          429,
          'private screenshot text and synthetic-secret',
          'rate_limit_error',
        ),
      ),
    );
    const settings: Record<string, unknown> = {
      AI_PROVIDER: 'claude',
      CLAUDE_API_KEY: 'synthetic-secret',
      AI_FALLBACK_ENABLED: false,
    };
    const agent = new LangChainAnalysisAgent({
      get: (key: string) => settings[key],
    } as unknown as ConfigService);
    // The retry on the same provider waits 1.5 s; the test does not.
    Object.assign(agent, { wait: () => Promise.resolve() });
    await expect(
      agent.defineTerm('private screenshot text', null),
    ).rejects.toHaveProperty('status', 429);
    expect(fetchMock).toHaveBeenCalledTimes(2);
    const logs = JSON.stringify((console.error as jest.Mock).mock.calls);
    expect(logs).not.toContain('synthetic-secret');
    expect(logs).not.toContain('private screenshot');
  });

  it.each(['gemini', 'claude'])(
    'completes real SDK fallback starting from %s with the shared LangChain core',
    async (primary) => {
      const definition = {
        found: true,
        term: 'hello',
        surfaceForm: 'hello',
        definition: 'A greeting.',
        partOfSpeech: 'interjection',
        pronunciation: null,
        example: null,
      };
      const googleAnswer = () =>
        new Response(
          JSON.stringify({
            candidates: [
              {
                content: {
                  role: 'model',
                  parts: [{ text: JSON.stringify(definition) }],
                },
                finishReason: 'STOP',
              },
            ],
            usageMetadata: {
              promptTokenCount: 100,
              candidatesTokenCount: 20,
              totalTokenCount: 120,
            },
          }),
          { headers: { 'content-type': 'application/json' } },
        );
      fetchMock.mockResolvedValueOnce(
        primary === 'claude'
          ? failure(429, 'Rate limited', 'rate_limit_error')
          : new Response(
              JSON.stringify({
                error: {
                  code: 429,
                  status: 'RESOURCE_EXHAUSTED',
                  message: 'Quota exhausted',
                },
              }),
              { status: 429, headers: { 'content-type': 'application/json' } },
            ),
      );
      fetchMock.mockImplementation(() =>
        Promise.resolve(
          primary === 'claude' ? googleAnswer() : reply(definition),
        ),
      );
      const settings: Record<string, unknown> = {
        AI_PROVIDER: primary,
        GOOGLE_API_KEY: 'google-test-key',
        CLAUDE_API_KEY: 'claude-test-key',
      };
      const agent = new LangChainAnalysisAgent({
        get: (key: string) => settings[key],
      } as unknown as ConfigService);
      await expect(agent.defineTerm('hello', null)).resolves.toEqual(
        definition,
      );
      expect(fetchMock).toHaveBeenCalledTimes(2);
      expect(console.warn).toHaveBeenCalledWith(
        expect.objectContaining({ aiFallback: true, from: primary }),
      );
    },
  );
});
