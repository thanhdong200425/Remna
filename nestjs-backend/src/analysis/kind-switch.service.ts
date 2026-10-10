import { HttpStatus, Injectable } from '@nestjs/common';
import { z } from 'zod';
import type { Prisma } from '../generated/prisma/client';
import { KindRegistry } from '../items/kind-registry';
import { AnalysisApiException } from './analysis-api.exception';
import {
  type AnalysisAgent,
  LangChainAnalysisAgent,
} from './analysis-agent.service';
import { type AnalysisRecord, AnalysisRepository } from './analysis.repository';
import type { AnalysisContext } from './analysis.schemas';
import {
  ImageStorageService,
  type SupportedImageMimeType,
} from './image-storage.service';
import type { KindHandler, WireKind } from './kind-handler';

/**
 * `Analysis.otherDrafts`. Key: the wire kind. Value: the draft of that kind,
 * or `null` when the agent found nothing of that kind.
 */
const otherDraftsSchema = z.record(
  z.string(),
  z.record(z.string(), z.unknown()).nullable(),
);

type OtherDrafts = z.infer<typeof otherDraftsSchema>;

/**
 * The user picks another kind for a draft.
 *
 * Each kind costs at most one agent call per screenshot. The draft of a kind
 * the user leaves is kept in `otherDrafts`, so a switch back needs no call.
 * A kind with no result is kept as `null`, so a second request needs no call
 * too.
 */
@Injectable()
export class KindSwitchService {
  private readonly agent: AnalysisAgent;

  constructor(
    private readonly repository: AnalysisRepository,
    private readonly storage: ImageStorageService,
    private readonly kinds: KindRegistry,
    agent: LangChainAnalysisAgent,
  ) {
    this.agent = agent;
  }

  /**
   * The kinds the app offers as chips: every kind the agent saw and every
   * kind that has a stored draft. The current kind and the kinds with no
   * result are left out.
   */
  alternativesOf(analysis: AnalysisRecord): WireKind[] {
    const others = otherDraftsSchema.parse(analysis.otherDrafts);
    const seen = new Set<string>(
      analysis.detectedKinds.map((kind) => this.kinds.forKind(kind).wireKind),
    );
    for (const [kind, draft] of Object.entries(others)) {
      if (draft === null) seen.delete(kind);
      else seen.add(kind);
    }
    seen.delete(this.kinds.forKind(analysis.kind).wireKind);

    return [...seen].flatMap((kind) => {
      const handler = this.kinds.forWire(kind);
      return handler ? [handler.wireKind] : [];
    });
  }

  /**
   * Returns the analysis on the kind of `target`. Idempotent: an analysis that
   * is on that kind already comes back as it is.
   */
  async switchTo(
    analysis: AnalysisRecord,
    target: KindHandler,
    context: AnalysisContext,
  ): Promise<AnalysisRecord> {
    if (target.kind === analysis.kind) return analysis;

    const others = otherDraftsSchema.parse(analysis.otherDrafts);
    const tried = Object.hasOwn(others, target.wireKind);
    const stored = tried ? others[target.wireKind] : null;
    if (tried && stored === null) throw this.notFound();

    const draft = tried
      ? (target.parseDraft(stored) as Prisma.InputJsonObject)
      : await this.extract(analysis, target, context, others);

    const current = this.kinds.forKind(analysis.kind);
    const remaining = Object.fromEntries(
      Object.entries(others).filter(([kind]) => kind !== target.wireKind),
    );
    const switched = await this.repository.switchKind({
      userId: analysis.userId,
      id: analysis.id,
      fromKind: analysis.kind,
      kind: target.kind,
      draft,
      otherDrafts: {
        ...remaining,
        [current.wireKind]: current.parseDraft(analysis.draft),
      } as Prisma.InputJsonObject,
    });
    if (!switched) {
      throw new AnalysisApiException(
        HttpStatus.CONFLICT,
        'DRAFT_CHANGED',
        'This draft changed in another request. Open it again.',
      );
    }
    return switched;
  }

  /** One agent call on the stored screenshot, for the kind the user picked. */
  private async extract(
    analysis: AnalysisRecord,
    target: KindHandler,
    context: AnalysisContext,
    others: OtherDrafts,
  ): Promise<Prisma.InputJsonObject> {
    const bytes = await this.storage.read(analysis.screenshot.storageKey);
    const { extraction } = await this.agent.analyzeAs(
      target.wireKind,
      bytes,
      // Only validated uploads are stored, so this is one of the three types.
      analysis.screenshot.mimeType as SupportedImageMimeType,
      context,
      (candidate) => {
        if (candidate.kind === target.wireKind)
          target.assertUsable?.(candidate);
      },
    );

    if (extraction.kind !== target.wireKind) {
      await this.repository.rememberMissingKind(analysis.userId, analysis.id, {
        ...others,
        [target.wireKind]: null,
      } as Prisma.InputJsonObject);
      throw this.notFound();
    }
    return target.draftFromExtraction(extraction, context);
  }

  /** The app shows its own text for this code, one per kind. */
  private notFound(): AnalysisApiException {
    return new AnalysisApiException(
      HttpStatus.UNPROCESSABLE_ENTITY,
      'KIND_NOT_FOUND',
      'Remnas found nothing of that kind in this screenshot.',
    );
  }
}
