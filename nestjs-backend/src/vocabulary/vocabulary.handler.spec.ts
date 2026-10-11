import type {
  AnalysisRecord,
  ItemRecord,
} from '../analysis/analysis.repository';
import { VocabularyDraftService } from './vocabulary-draft.service';
import { VocabularyHandler } from './vocabulary.handler';

const draft = {
  sourceSentence: 'The proposal was met with considerable skepticism.',
  candidates: [
    {
      term: 'skepticism',
      surfaceForm: 'skepticism',
      definition: 'An attitude of doubting whether something is true.',
      partOfSpeech: 'noun',
      pronunciation: null,
      example: null,
      origin: 'detected',
    },
  ],
  selectedTerm: null,
};

const analysis = { id: 'analysis-1', draft } as unknown as AnalysisRecord;

const card = {
  term: ' skepticism ',
  definition: 'Doubt about whether something is true.',
  partOfSpeech: 'noun',
  pronunciation: ' ',
  example: null,
};

describe(VocabularyHandler.name, () => {
  const handler = new VocabularyHandler(new VocabularyDraftService());

  // The client reviews only the card. The sentence is not editable, so it is
  // read from the draft the server stored, and a value in the body is ignored.
  it('takes sourceSentence from the stored draft', () => {
    const built = handler.buildItem(analysis, {
      ...card,
      sourceSentence: 'A sentence the client made up.',
    });

    expect(built).toEqual({
      externalId: null,
      payload: {
        term: 'skepticism',
        definition: 'Doubt about whether something is true.',
        partOfSpeech: 'noun',
        pronunciation: null,
        example: null,
        sourceSentence: 'The proposal was met with considerable skepticism.',
      },
    });
  });

  it('rejects a card missing its required fields', () => {
    expect.assertions(1);
    try {
      handler.buildItem(analysis, { ...card, definition: ' ' });
    } catch (error) {
      expect(error).toMatchObject({
        response: { code: 'INVALID_VOCABULARY_DRAFT' },
      });
    }
  });

  it('returns the same item fields as v1', () => {
    const built = handler.buildItem(analysis, card);
    const stored = { payload: built.payload } as unknown as ItemRecord;

    expect(handler.itemFields(stored)).toEqual({
      term: 'skepticism',
      definition: 'Doubt about whether something is true.',
      partOfSpeech: 'noun',
      pronunciation: null,
      example: null,
      sourceSentence: 'The proposal was met with considerable skepticism.',
    });
  });
});
