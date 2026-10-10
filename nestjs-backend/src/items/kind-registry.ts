import { Inject, Injectable } from '@nestjs/common';
import { KIND_HANDLERS, type KindHandler } from '../analysis/kind-handler';
import type { AnalysisKind } from '../generated/prisma/client';

/** Finds the handler for a kind. `ItemsModule` lists the handlers. */
@Injectable()
export class KindRegistry {
  private readonly byKind = new Map<AnalysisKind, KindHandler>();
  private readonly byWireKind = new Map<string, KindHandler>();

  constructor(@Inject(KIND_HANDLERS) handlers: KindHandler[]) {
    for (const handler of handlers) {
      if (
        this.byKind.has(handler.kind) ||
        this.byWireKind.has(handler.wireKind)
      ) {
        throw new Error(`Two handlers are registered for ${handler.kind}`);
      }
      this.byKind.set(handler.kind, handler);
      this.byWireKind.set(handler.wireKind, handler);
    }
  }

  /** For a stored kind. A missing handler is a server bug, so this throws. */
  forKind(kind: AnalysisKind): KindHandler {
    const handler = this.byKind.get(kind);
    if (!handler) throw new Error(`No handler is registered for ${kind}`);
    return handler;
  }

  /** For a kind name from the agent, which can also be `unsupported`. */
  forWire(kind: string): KindHandler | undefined {
    return this.byWireKind.get(kind);
  }
}
