import { ChatAnthropic } from '@langchain/anthropic';
import {
  HumanMessage,
  SystemMessage,
  isAIMessage,
  type ContentBlock as LangChainContentBlock,
} from '@langchain/core/messages';
import { z, type ZodType } from 'zod';
import sharp from 'sharp';
import {
  AiProviderHttpError,
  AiRefusalError,
  type ContentBlock,
  InvalidAgentOutputError,
} from './ai-provider';

const creditErrorSchema = z.object({
  status: z.literal(400),
  error: z.object({
    error: z.object({
      type: z.literal('invalid_request_error'),
      message: z.string(),
    }),
  }),
});

async function claudeContent(
  block: ContentBlock,
): Promise<LangChainContentBlock> {
  if (block.type === 'text') return block;
  let data = block.data;
  let mediaType = block.mimeType;
  const bytes = Buffer.from(data, 'base64');
  const metadata = await sharp(bytes).metadata();
  // Remnas accepts 10 MB raw images and long screenshots. Claude's limit is
  // 10 MB after base64 encoding, and 8,000 px per edge. Adapt only the outbound
  // copy; the stored original and public upload limits remain unchanged.
  if (
    data.length > 10 * 1024 * 1024 ||
    metadata.width > 8_000 ||
    metadata.height > 8_000
  ) {
    const resized = await sharp(bytes)
      .resize({
        width: 2_576,
        height: 2_576,
        fit: 'inside',
        withoutEnlargement: true,
      })
      .flatten({ background: '#ffffff' })
      .jpeg({ quality: 90 })
      .toBuffer();
    data = resized.toString('base64');
    mediaType = 'image/jpeg';
  }
  return {
    type: 'image',
    source: { type: 'base64', media_type: mediaType, data },
  };
}

/** One request only. The agent owns the shared retry/fallback and time budget. */
export async function invokeClaude<T>(input: {
  apiKey: string;
  model: string;
  schema: ZodType<T>;
  systemPrompt: string;
  contentBlocks: ContentBlock[];
  signal: AbortSignal;
  /** Repairs the raw tool input before Zod validates it. */
  prepare?: (raw: unknown) => unknown;
}): Promise<T> {
  const content = await Promise.all(input.contentBlocks.map(claudeContent));
  const model = new ChatAnthropic({
    apiKey: input.apiKey,
    model: input.model,
    maxTokens: 4_096,
    maxRetries: 0,
    outputConfig: { effort: 'low' },
    // A forced tool call needs thinking off. Haiku 5.5 allows this at low effort.
    thinking: { type: 'disabled' },
  });
  // A forced tool call, not native JSON schema output: native output allows at
  // most 16 nullable or union fields, and the extraction schema has 32 (the API
  // answers 400). Tool input is not constrained while the model writes it, so
  // the original Zod schema validates it before any data is returned.
  const structured = model.withStructuredOutput(z.toJSONSchema(input.schema), {
    method: 'functionCalling',
    includeRaw: true,
  });
  let result: Awaited<ReturnType<typeof structured.invoke>>;
  try {
    result = await structured.invoke(
      [new SystemMessage(input.systemPrompt), new HumanMessage({ content })],
      { signal: input.signal },
    );
  } catch (error) {
    // Older credit/spend failures can be 400. Never fallback on ordinary 400s.
    const credit = creditErrorSchema.safeParse(error);
    if (
      credit.success &&
      /^(?:your credit balance is too low|you have reached (?:your |the )?(?:monthly |organization |workspace )?spend limit)/i.test(
        credit.data.error.error.message,
      )
    ) {
      throw new AiProviderHttpError(400, true);
    }
    throw error;
  }
  if (!isAIMessage(result.raw))
    throw new InvalidAgentOutputError('AI returned an invalid message');
  console.log({
    aiProvider: 'claude',
    aiUsage: input.model,
    inputTokens: result.raw.usage_metadata?.input_tokens,
    outputTokens: result.raw.usage_metadata?.output_tokens,
  });
  // `max_tokens` cuts the tool input; `refusal` has none. Only a finished tool call counts.
  const stopReason = z
    .object({ stop_reason: z.string() })
    .safeParse(result.raw.response_metadata).data?.stop_reason;
  if (stopReason === 'refusal') throw new AiRefusalError();
  if (stopReason !== 'tool_use') {
    throw new InvalidAgentOutputError('AI did not complete structured output');
  }
  // Not `result.parsed`: LangChain sets it to null when the tool input breaks
  // the JSON schema, which hides what `prepare` can repair.
  const toolInput: unknown = result.raw.tool_calls?.[0]?.args;
  const parsed = input.schema.safeParse(
    input.prepare ? input.prepare(toolInput) : toolInput,
  );
  if (!parsed.success)
    throw new InvalidAgentOutputError('AI returned invalid structured output');
  return parsed.data;
}
