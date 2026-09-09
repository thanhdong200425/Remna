import { validateVocabularyCard } from "@/lib/vocabulary-card-validation";
import type { VocabularyCard } from "@/types/vocabulary";

const validCard = (
  overrides: Partial<VocabularyCard> = {},
): VocabularyCard => ({
  term: "skepticism",
  definition: "An attitude of doubting whether something is true or useful.",
  partOfSpeech: "noun",
  pronunciation: "/ˈskɛp.tɪ.sɪ.zəm/",
  example: "The proposal was met with considerable skepticism.",
  ...overrides,
});

describe(validateVocabularyCard.name, () => {
  it("accepts a complete card and one with only the required fields", () => {
    expect(validateVocabularyCard(validCard())).toEqual({});
    expect(
      validateVocabularyCard(
        validCard({ partOfSpeech: null, pronunciation: null, example: null }),
      ),
    ).toEqual({});
  });

  it("requires a term and a definition", () => {
    expect(
      validateVocabularyCard(validCard({ term: "  ", definition: "" })),
    ).toEqual({
      term: "Term is required.",
      definition: "Definition is required.",
    });
  });

  it("enforces the length limits on every field", () => {
    expect(
      validateVocabularyCard(
        validCard({
          term: "a".repeat(201),
          definition: "b".repeat(1_001),
          partOfSpeech: "c".repeat(51),
          pronunciation: "d".repeat(101),
          example: "e".repeat(1_001),
        }),
      ),
    ).toMatchObject({
      term: expect.stringContaining("200"),
      definition: expect.stringContaining("1000"),
      partOfSpeech: expect.stringContaining("50"),
      pronunciation: expect.stringContaining("100"),
      example: expect.stringContaining("1000"),
    });
  });
});
