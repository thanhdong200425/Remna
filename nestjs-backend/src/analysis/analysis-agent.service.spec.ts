import type { ConfigService } from '@nestjs/config';
import {
  InvalidAgentOutputError,
  LangChainAnalysisAgent,
} from './analysis-agent.service';
import type { AgentExtraction } from './analysis.schemas';

const context = {
  now: '2026-09-01T12:00:00+07:00',
  timeZone: 'Asia/Ho_Chi_Minh',
  locale: 'en-VN',
};

const extraction = { kind: 'vocabulary' } as unknown as AgentExtraction;

/**
 * Stands in for the model call so only the retry loop around it is exercised.
 * `invoke` is private, so the stub is installed as an own property.
 */
function stubbedAgent(): {
  agent: LangChainAnalysisAgent;
  invoke: jest.Mock<Promise<AgentExtraction>, []>;
} {
  const agent = new LangChainAnalysisAgent({
    get: () => 'test-key',
  } as unknown as ConfigService);
  const invoke = jest
    .fn<Promise<AgentExtraction>, []>()
    .mockResolvedValue(extraction);
  Object.assign(agent, { invoke });
  return { agent, invoke };
}

function analyze(
  agent: LangChainAnalysisAgent,
  validate: (value: AgentExtraction) => void,
): Promise<{ extraction: AgentExtraction; attemptCount: number }> {
  return agent.analyze(Buffer.from('img'), 'image/png', context, validate);
}

describe(LangChainAnalysisAgent.name, () => {
  // Output that parses can still be unusable, and the caller is the only one
  // who knows that. Rejecting it has to buy an attempt, not fail the request.
  it('spends another attempt when the caller rejects an extraction', async () => {
    const { agent, invoke } = stubbedAgent();
    const validate = jest.fn().mockImplementationOnce(() => {
      throw new InvalidAgentOutputError('nothing usable');
    });

    await expect(analyze(agent, validate)).resolves.toEqual({
      extraction,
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
      attemptCount: 1,
    });
    expect(invoke).toHaveBeenCalledTimes(1);
  });
});
