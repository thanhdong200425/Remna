import type { SupportedImageMimeType } from './image-storage.service';

export type AiProvider = 'gemini' | 'claude';

export type ContentBlock =
  | { type: 'text'; text: string }
  | { type: 'image'; data: string; mimeType: SupportedImageMimeType };

export class InvalidAgentOutputError extends Error {
  constructor(message: string) {
    super(message);
    this.name = 'InvalidAgentOutputError';
  }
}

/**
 * The model declined to answer (Claude `stop_reason: refusal`). Unlike other
 * invalid output, the other provider may answer, so the agent can switch.
 */
export class AiRefusalError extends InvalidAgentOutputError {
  constructor() {
    super('AI declined to answer');
    this.name = 'AiRefusalError';
  }
}

/** Keeps provider error bodies, screenshots and credentials out of thrown errors. */
export class AiProviderHttpError extends Error {
  constructor(
    readonly status: number,
    readonly creditExhausted = false,
  ) {
    super('AI provider request failed');
    this.name = 'AiProviderHttpError';
  }
}
