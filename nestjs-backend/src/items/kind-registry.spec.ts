import type { KindHandler } from '../analysis/kind-handler';
import { AnalysisKind } from '../generated/prisma/client';
import { KindRegistry } from './kind-registry';

function handler(kind: AnalysisKind, wireKind: string): KindHandler {
  return { kind, wireKind } as unknown as KindHandler;
}

describe(KindRegistry.name, () => {
  const calendar = handler(AnalysisKind.CALENDAR, 'calendar');

  it('finds a handler by its stored kind and by its wire kind', () => {
    const registry = new KindRegistry([calendar]);

    expect(registry.forKind(AnalysisKind.CALENDAR)).toBe(calendar);
    expect(registry.forWire('calendar')).toBe(calendar);
  });

  // A stored row always has a kind, so a missing handler is a server bug. The
  // agent can also answer `unsupported`, which is why that lookup may be empty.
  it('throws for a stored kind with no handler but not for an unknown wire kind', () => {
    const registry = new KindRegistry([calendar]);

    expect(() => registry.forKind(AnalysisKind.VOCABULARY)).toThrow(
      'No handler is registered for VOCABULARY',
    );
    expect(registry.forWire('unsupported')).toBeUndefined();
  });

  it('refuses two handlers for one kind', () => {
    expect(
      () =>
        new KindRegistry([
          calendar,
          handler(AnalysisKind.CALENDAR, 'calendar'),
        ]),
    ).toThrow('Two handlers are registered for CALENDAR');
  });
});
