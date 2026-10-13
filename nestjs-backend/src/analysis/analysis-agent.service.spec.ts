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
  invoke: jest.Mock<Promise<AgentExtraction>, unknown[]>;
} {
  const agent = new LangChainAnalysisAgent({
    get: () => 'test-key',
  } as unknown as ConfigService);
  const invoke = jest
    .fn<Promise<AgentExtraction>, unknown[]>()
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
  it('takes the model from GOOGLE_AI_MODEL, and has a default without it', () => {
    const configured = new LangChainAnalysisAgent({
      get: (key: string) =>
        key === 'GOOGLE_AI_MODEL' ? 'gemini-3.5-pro' : 'test-key',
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
    ).resolves.toEqual({ extraction, attemptCount: 2 });
    expect(invoke).toHaveBeenCalledTimes(2);
  });
});
