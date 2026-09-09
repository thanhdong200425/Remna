import { HttpStatus, Injectable } from '@nestjs/common';
import { AnalysisApiException } from '../analysis/analysis-api.exception';
import { InvalidAgentOutputError } from '../analysis/analysis-agent.service';
import type { AgentExtraction } from '../analysis/analysis.schemas';
import {
  type StoredCandidate,
  type TermDefinition,
  type VocabularyDraft,
  vocabularyDraftSchema,
  vocabularyItemInputSchema,
} from './vocabulary.schemas';

export type VocabularyItemValues = {
  term: string;
  definition: string;
  partOfSpeech: string | null;
  pronunciation: string | null;
  example: string | null;
};

@Injectable()
export class VocabularyDraftService {
  fromExtraction(extraction: AgentExtraction): VocabularyDraft {
    const candidates = this.selectableCandidates(extraction);
    this.assertAny(candidates);

    return vocabularyDraftSchema.parse({
      sourceSentence: this.nullWhenBlank(extraction.sourceSentence),
      candidates,
      selectedTerm: null,
    });
  }

  /**
   * The same emptiness check, callable from inside the agent's retry loop.
   * `fromExtraction` runs after the retries are over, so on its own it turns a
   * retryable extraction into a failed analysis.
   */
  assertSelectable(extraction: AgentExtraction): void {
    this.assertAny(this.selectableCandidates(extraction));
  }

  fromDefinition(definition: TermDefinition): StoredCandidate | null {
    if (!definition.found) return null;
    return this.toStoredCandidate(
      {
        term: definition.term ?? '',
        surfaceForm: definition.surfaceForm ?? definition.term ?? '',
        definition: definition.definition ?? '',
        partOfSpeech: definition.partOfSpeech,
        pronunciation: definition.pronunciation,
        example: definition.example,
      },
      'typed',
    );
  }

  validateItem(input: unknown): VocabularyItemValues {
    const parsed = vocabularyItemInputSchema.safeParse(input);
    if (!parsed.success) {
      throw new AnalysisApiException(
        HttpStatus.UNPROCESSABLE_ENTITY,
        'INVALID_VOCABULARY_DRAFT',
        'Review the highlighted vocabulary fields.',
        Object.fromEntries(
          parsed.error.issues.map((issue) => [
            issue.path.join('.'),
            issue.message,
          ]),
        ),
      );
    }

    const term = this.nullWhenBlank(parsed.data.term);
    const definition = this.nullWhenBlank(parsed.data.definition);
    const fieldErrors: Record<string, string> = {};
    if (!term) fieldErrors.term = 'Term is required.';
    if (!definition) fieldErrors.definition = 'Definition is required.';

    if (!term || !definition) {
      throw new AnalysisApiException(
        HttpStatus.UNPROCESSABLE_ENTITY,
        'INVALID_VOCABULARY_DRAFT',
        'Review the highlighted vocabulary fields.',
        fieldErrors,
      );
    }

    return {
      term,
      definition,
      partOfSpeech: this.nullWhenBlank(parsed.data.partOfSpeech),
      pronunciation: this.nullWhenBlank(parsed.data.pronunciation),
      example: this.nullWhenBlank(parsed.data.example),
    };
  }

  private selectableCandidates(extraction: AgentExtraction): StoredCandidate[] {
    const candidates: StoredCandidate[] = [];
    const seen = new Set<string>();

    for (const candidate of extraction.candidates) {
      const stored = this.toStoredCandidate(candidate, 'detected');
      if (!stored) continue;
      const key = stored.term.toLocaleLowerCase();
      if (seen.has(key)) continue;
      seen.add(key);
      candidates.push(stored);
    }

    return candidates;
  }

  private assertAny(candidates: StoredCandidate[]): void {
    // Retryable: the extraction claimed a vocabulary screenshot but gave us
    // nothing selectable, so there is no draft to show.
    if (candidates.length === 0) {
      throw new InvalidAgentOutputError(
        'Gemini returned no usable vocabulary candidates',
      );
    }
  }

  private toStoredCandidate(
    candidate: {
      term: string;
      surfaceForm: string;
      definition: string;
      partOfSpeech: string | null;
      pronunciation: string | null;
      example: string | null;
    },
    origin: StoredCandidate['origin'],
  ): StoredCandidate | null {
    const term = this.nullWhenBlank(candidate.term);
    const surfaceForm = this.nullWhenBlank(candidate.surfaceForm) ?? term;
    const definition = this.nullWhenBlank(candidate.definition);
    if (!term || !surfaceForm || !definition) return null;

    return {
      term,
      surfaceForm,
      definition,
      partOfSpeech: this.nullWhenBlank(candidate.partOfSpeech),
      pronunciation: this.nullWhenBlank(candidate.pronunciation),
      example: this.nullWhenBlank(candidate.example),
      origin,
    };
  }

  private nullWhenBlank(value: string | null | undefined): string | null {
    const trimmed = value?.trim();
    return trimmed ? trimmed : null;
  }
}
