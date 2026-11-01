import { HttpStatus, Injectable } from '@nestjs/common';
import { z } from 'zod';
import { AnalysisStatus, type Prisma } from '../generated/prisma/client';
import { KindRegistry } from '../items/kind-registry';
import { ScanUsageService, type ScanTicket } from '../usage/scan-usage.service';
import { AnalysisApiException } from './analysis-api.exception';
import {
  type AnalysisAgent,
  LangChainAnalysisAgent,
  MAX_AGENT_MS,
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
 * How long one request may hold the switch lock of a draft. Longer than the
 * longest agent call, so the lock never ends while its request still runs.
 */
const SWITCH_LOCK_MS = MAX_AGENT_MS + 60_000;

/**
 * The user picks another kind for a draft.
 *
 * Each kind costs at most one agent call per screenshot. That call costs one
 * scan of the week when it has a result (`ScanUsageService`). The draft of a
 * kind the user leaves is kept in `otherDrafts`, so a switch back needs no
 * call. A kind with no result is kept as `null`, so a second request needs no
 * call too.
 *
 * This also holds for requests that arrive at the same moment: a request
 * takes the switch lock of the draft before it calls the agent, and then
 * reads the draft again.
 */
@Injectable()
export class KindSwitchService {
  private readonly agent: AnalysisAgent;

  constructor(
    private readonly repository: AnalysisRepository,
    private readonly storage: ImageStorageService,
    private readonly kinds: KindRegistry,
    private readonly usage: ScanUsageService,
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
    const ready = await this.withoutAgent(analysis, target);
    if (ready) return ready;

    // Only one request may run the agent for this draft.
    const now = new Date();
    const lock = await this.repository.lockKindSwitch(
      analysis.userId,
      analysis.id,
      now,
      new Date(now.getTime() + SWITCH_LOCK_MS),
    );
    if (!lock) throw this.inProgress();

    try {
      // Another request can have finished between the first read and the
      // lock. Without this second read, this request would call the agent
      // for a kind that has an answer already.
      const fresh = await this.repository.findAnalysis(
        analysis.userId,
        analysis.id,
      );
      if (!fresh || fresh.status === AnalysisStatus.CONFIRMED) {
        throw this.draftChanged();
      }
      const done = await this.withoutAgent(fresh, target);
      if (done) return done;

      const others = otherDraftsSchema.parse(fresh.otherDrafts);
      // Only this path calls the agent, so only this path costs a scan.
      const ticket: ScanTicket = fresh.sample
        ? await this.usage.reserveSampleSwitch(fresh.userId)
        : await this.usage.reserve(fresh.userId, { sample: false });
      try {
        const draft = await this.extract(fresh, target, context, others);
        return await this.store(fresh, target, draft, others);
      } catch (error) {
        // An error with a code (`KIND_NOT_FOUND`, `DRAFT_CHANGED`) comes
        // after the agent answered. Every other error means it did not.
        await this.usage.release(
          ticket,
          error instanceof AnalysisApiException ? 'no_result' : 'server_error',
        );
        throw error;
      }
    } finally {
      await this.repository.unlockKindSwitch(
        analysis.userId,
        analysis.id,
        lock,
      );
    }
  }

  /**
   * Every answer that needs no agent call: the kind the draft is on, a kind
   * with a stored draft, and a kind the agent found nothing of. Returns null
   * when only the agent can answer.
   */
  private async withoutAgent(
    analysis: AnalysisRecord,
    target: KindHandler,
  ): Promise<AnalysisRecord | null> {
    if (target.kind === analysis.kind) return analysis;

    const others = otherDraftsSchema.parse(analysis.otherDrafts);
    if (!Object.hasOwn(others, target.wireKind)) return null;

    const stored = others[target.wireKind];
    if (stored === null) throw this.notFound();
    return this.store(
      analysis,
      target,
      target.parseDraft(stored) as Prisma.InputJsonObject,
      others,
    );
  }

  /** Moves the analysis to `draft`, and keeps the draft it leaves. */
  private async store(
    analysis: AnalysisRecord,
    target: KindHandler,
    draft: Prisma.InputJsonObject,
    others: OtherDrafts,
  ): Promise<AnalysisRecord> {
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
    if (!switched) throw this.draftChanged();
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

  private draftChanged(): AnalysisApiException {
    return new AnalysisApiException(
      HttpStatus.CONFLICT,
      'DRAFT_CHANGED',
      'This draft changed in another request. Open it again.',
    );
  }

  /** Another request holds the switch lock. The text names no button. */
  private inProgress(): AnalysisApiException {
    return new AnalysisApiException(
      HttpStatus.CONFLICT,
      'KIND_SWITCH_IN_PROGRESS',
      'Remnas is still reading this screenshot. Try again in a moment.',
    );
  }
}
