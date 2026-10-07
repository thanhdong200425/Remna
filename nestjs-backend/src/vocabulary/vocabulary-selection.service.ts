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
import { VocabularyDraftService } from './vocabulary-draft.service';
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

  constructor(
    private readonly repository: AnalysisRepository,
    private readonly draftService: VocabularyDraftService,
    agent: LangChainAnalysisAgent,
  ) {
    this.agent = agent;
  }

  async selectTerm(analysis: AnalysisRecord, input: unknown): Promise<unknown> {
    const raw = (input as { term?: unknown } | null | undefined)?.term;
    const body = selectTermSchema.safeParse({
      term: typeof raw === 'string' ? raw.trim() : raw,
    });
    if (!body.success) {
      throw new AnalysisApiException(
        HttpStatus.BAD_REQUEST,
        'INVALID_TERM',
        'Enter a word to look up.',
      );
    }

    const draft = vocabularyDraftSchema.parse(analysis.draft);
    const term = body.data.term;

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

    const definition = await this.define(term, draft.sourceSentence);
    const candidate = this.draftService.fromDefinition(definition);
    if (!candidate) {
      throw new AnalysisApiException(
        HttpStatus.UNPROCESSABLE_ENTITY,
        'TERM_NOT_DEFINABLE',
        'Remnas could not define that word. Check the spelling and try again.',
      );
    }

    return this.persist(analysis.id, {
      sourceSentence: draft.sourceSentence,
      candidates: this.append(draft.candidates, candidate),
      selectedTerm: candidate.term,
    });
  }

  private async define(term: string, sourceSentence: string | null) {
    try {
      return await this.agent.defineTerm(term, sourceSentence);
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
