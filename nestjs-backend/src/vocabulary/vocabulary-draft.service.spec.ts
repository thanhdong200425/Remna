import { HttpStatus } from '@nestjs/common';
import { InvalidAgentOutputError } from '../analysis/analysis-agent.service';
import type { AgentExtraction } from '../analysis/analysis.schemas';
import { VocabularyDraftService } from './vocabulary-draft.service';

const candidate = {
  term: 'skepticism',
  surfaceForm: 'skepticism',
  definition: 'An attitude of doubting whether something is true or useful.',
  partOfSpeech: 'noun',
  pronunciation: '/ˈskɛp.tɪ.sɪ.zəm/',
  example: null,
};

const extraction = (
  overrides: Partial<AgentExtraction> = {},
): AgentExtraction => ({
  kind: 'vocabulary',
  alternativeKinds: [],
  unsupportedReason: null,
  unsupportedMessage: null,
  title: null,
  startDate: null,
  startTime: null,
  endDate: null,
  endTime: null,
  durationMinutes: null,
  timeZone: null,
  location: null,
  notes: null,
  reminderMinutesBeforeStart: null,
  needsReviewFields: [],
  multipleEventsDetected: false,
  allDayDetected: false,
  recurrenceDetected: false,
  sourceSentence: 'The proposal was met with considerable skepticism.',
  candidates: [candidate],
  places: [],
  contacts: [],
  tasks: [],
  reminders: [],
  noteTitle: null,
  noteText: null,
  noteLinks: [],
  ...overrides,
});

describe(VocabularyDraftService.name, () => {
  const service = new VocabularyDraftService();

  it('stamps every detected candidate and keeps the source sentence', () => {
    expect(service.fromExtraction(extraction())).toEqual({
      sourceSentence: 'The proposal was met with considerable skepticism.',
      selectedTerm: null,
      candidates: [{ ...candidate, origin: 'detected' }],
    });
  });

  it('trims values, nulls blank optionals, and drops duplicate terms', () => {
    const draft = service.fromExtraction(
      extraction({
        candidates: [
          {
            ...candidate,
            term: '  skepticism  ',
            partOfSpeech: '   ',
            pronunciation: null,
          },
          { ...candidate, term: 'SKEPTICISM' },
          { ...candidate, term: 'proposal', surfaceForm: 'proposal' },
        ],
      }),
    );

    expect(draft.candidates).toHaveLength(2);
    expect(draft.candidates[0]).toMatchObject({
      term: 'skepticism',
      partOfSpeech: null,
    });
    expect(draft.candidates[1]).toMatchObject({ term: 'proposal' });
  });

  it('treats a vocabulary extraction with no usable candidate as retryable', () => {
    expect(() =>
      service.fromExtraction(extraction({ candidates: [] })),
    ).toThrow(InvalidAgentOutputError);
  });

  // The agent calls this one between attempts, where a retry is still possible.
  it('rejects an unusable extraction from inside the retry loop', () => {
    expect(() =>
      service.assertSelectable(extraction({ candidates: [] })),
    ).toThrow(InvalidAgentOutputError);
    expect(() =>
      service.assertSelectable(
        extraction({ candidates: [{ ...candidate, definition: '  ' }] }),
      ),
    ).toThrow(InvalidAgentOutputError);
    expect(() => service.assertSelectable(extraction())).not.toThrow();
  });

  it('normalizes a reviewed card before persistence', () => {
    expect(
      service.validateItem({
        term: '  skepticism ',
        definition: ' An attitude of doubting. ',
        partOfSpeech: '  ',
        pronunciation: null,
        example: '  The board was skeptical. ',
      }),
    ).toEqual({
      term: 'skepticism',
      definition: 'An attitude of doubting.',
      partOfSpeech: null,
      pronunciation: null,
      example: 'The board was skeptical.',
    });
  });

  it('rejects a card missing its required fields', () => {
    expect.assertions(2);
    try {
      service.validateItem({
        term: '   ',
        definition: null,
        partOfSpeech: null,
        pronunciation: null,
        example: null,
      });
    } catch (error) {
      expect(error).toMatchObject({ status: HttpStatus.UNPROCESSABLE_ENTITY });
      expect(error).toMatchObject({
        response: {
          code: 'INVALID_VOCABULARY_DRAFT',
          fieldErrors: {
            term: 'Term is required.',
            definition: 'Definition is required.',
          },
        },
      });
    }
  });
});
