import type { VocabularyCard, VocabularyField } from "@/types/vocabulary";

export type VocabularyCardErrors = Partial<Record<VocabularyField, string>>;

const limits: Record<VocabularyField, number> = {
  term: 200,
  definition: 1_000,
  partOfSpeech: 50,
  pronunciation: 100,
  example: 1_000,
};

function tooLong(
  value: string | null,
  field: VocabularyField,
): string | undefined {
  if (value && value.length > limits[field]) {
    return `Keep this under ${limits[field]} characters.`;
  }
  return undefined;
}

export function validateVocabularyCard(
  card: VocabularyCard,
): VocabularyCardErrors {
  const errors: VocabularyCardErrors = {};

  if (!card.term.trim()) {
    errors.term = "Term is required.";
  } else {
    errors.term = tooLong(card.term, "term");
  }

  if (!card.definition.trim()) {
    errors.definition = "Definition is required.";
  } else {
    errors.definition = tooLong(card.definition, "definition");
  }

  errors.partOfSpeech = tooLong(card.partOfSpeech, "partOfSpeech");
  errors.pronunciation = tooLong(card.pronunciation, "pronunciation");
  errors.example = tooLong(card.example, "example");

  for (const key of Object.keys(errors) as VocabularyField[]) {
    if (!errors[key]) delete errors[key];
  }
  return errors;
}
