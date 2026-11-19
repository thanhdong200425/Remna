import { HttpStatus, Injectable } from '@nestjs/common';
import { AnalysisApiException } from '../analysis/analysis-api.exception';
import {
  type AnalysisAgent,
  LangChainAnalysisAgent,
} from '../analysis/analysis-agent.service';
import {
  type AnalysisRecord,
  AnalysisRepository,
} from '../analysis/analysis.repository';
import type { AppLanguage } from '../common/language';
import { VocabularyDraftService } from './vocabulary-draft.service';
import { WordLookupUsageService } from '../usage/word-lookup-usage.service';
import {
  MAX_STORED_CANDIDATES,
  type StoredCandidate,
  type VocabularyDraft,
  selectTermSchema,
  vocabularyDraftSchema,
} from './vocabulary.schemas';

/**
 * The typed-word fallback: "Don't see your word? Type another word."
 *
 * Tapping a listed candidate never reaches the server — its card already
 * shipped with the analyze response. This path exists only for a word the
 * agent did not list, and it defines that word from the stored sentence
 * rather than re-reading the screenshot.
 */
@Injectable()
export class VocabularySelectionService {
  private readonly agent: AnalysisAgent;
  /** Only in-flight work; no word or definition is cached outside the draft. */
  private readonly pending = new Map<string, Promise<unknown>>();

  constructor(
    private readonly repository: AnalysisRepository,
    private readonly draftService: VocabularyDraftService,
    agent: LangChainAnalysisAgent,
    private readonly usage: WordLookupUsageService,
  ) {
    this.agent = agent;
  }

  async selectTerm(analysis: AnalysisRecord, input: unknown): Promise<unknown> {
    const raw = input as { term?: unknown; language?: unknown } | null;
    const body = selectTermSchema.safeParse({
      term: typeof raw?.term === 'string' ? raw.term.trim() : raw?.term,
      language: raw?.language,
    });
    if (!body.success) {
      throw new AnalysisApiException(
        HttpStatus.BAD_REQUEST,
        'INVALID_TERM',
        'Enter a word to look up.',
      );
    }

    const draft = vocabularyDraftSchema.parse(analysis.draft);
    const { term, language } = body.data;

    // Retyping a word that is already on the list must not cost a model call.
    const existing = draft.candidates.find(
      (candidate) =>
        candidate.term.toLocaleLowerCase() === term.toLocaleLowerCase(),
    );
    if (existing) {
      return this.persist(analysis.id, {
        ...draft,
        selectedTerm: existing.term,
      });
    }

    // The deployed API has one process. Coalesce before reserving either budget.
    // Account + draft version keep separate users and contexts apart. The
    // language is in the key too: it changes the definition.
    const key = JSON.stringify([
      analysis.userId,
      analysis.id,
      analysis.updatedAt.toISOString(),
      term.toLocaleLowerCase(),
      language,
    ]);
    const pending = this.pending.get(key);
    if (pending) return pending;
    const work = this.defineAndPersist(analysis, draft, term, language);
    this.pending.set(key, work);
    try {
      return await work;
    } finally {
      this.pending.delete(key);
    }
  }

  private async defineAndPersist(
    analysis: AnalysisRecord,
    draft: VocabularyDraft,
    term: string,
    language: AppLanguage,
  ): Promise<unknown> {
    const ticket = await this.usage.reserve(analysis.userId);
    let noDefinition = false;
    try {
      const definition = await this.define(
        term,
        draft.sourceSentence,
        language,
      );
      const candidate = this.draftService.fromDefinition(definition);
      if (!candidate) {
        noDefinition = true;
        throw new AnalysisApiException(
          HttpStatus.UNPROCESSABLE_ENTITY,
          'TERM_NOT_DEFINABLE',
          'Remnas could not define that word. Check the spelling and try again.',
        );
      }

      return await this.persist(analysis.id, {
        sourceSentence: draft.sourceSentence,
        candidates: this.append(draft.candidates, candidate),
        selectedTerm: candidate.term,
      });
    } catch (error) {
      if (!noDefinition) await this.usage.release(ticket);
      throw error;
    }
  }

  private async define(
    term: string,
    sourceSentence: string | null,
    language: AppLanguage,
  ) {
    try {
      return await this.agent.defineTerm(term, sourceSentence, language);
    } catch (error) {
      if (error instanceof Error && error.name === 'TimeoutError') {
        throw new AnalysisApiException(
          HttpStatus.GATEWAY_TIMEOUT,
          'ANALYSIS_TIMEOUT',
          'Looking up that word timed out. Try again.',
        );
      }
      throw new AnalysisApiException(
        HttpStatus.BAD_GATEWAY,
        'ANALYSIS_UNAVAILABLE',
        'Word lookup is unavailable. Try again.',
      );
    }
  }

  /** Keep the row bounded. Detected candidates are never evicted. */
  private append(
    candidates: StoredCandidate[],
    candidate: StoredCandidate,
  ): StoredCandidate[] {
    const next = [...candidates, candidate];
    while (next.length > MAX_STORED_CANDIDATES) {
      const oldestTyped = next.findIndex((entry) => entry.origin === 'typed');
      if (oldestTyped === -1) break;
      next.splice(oldestTyped, 1);
    }
    return next;
  }

  private async persist(
    analysisId: string,
    draft: VocabularyDraft,
  ): Promise<unknown> {
    const updated = await this.repository.updateDraft(
      analysisId,
      vocabularyDraftSchema.parse(draft),
    );
    return {
      analysisId: updated.id,
      kind: 'vocabulary',
      draft: vocabularyDraftSchema.parse(updated.draft),
    };
  }
}
