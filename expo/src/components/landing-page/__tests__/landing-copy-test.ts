import { landingCopy } from "@/components/landing-page/landing-copy";

describe("landing page product boundaries", () => {
  it.each(["en", "vi"] as const)(
    "keeps %s use cases within the approved MVP actions",
    (locale) => {
      expect(Object.keys(landingCopy[locale].cases)).toEqual([
        "title",
        "body",
        "source",
        "calendar",
        "vocabulary",
        "calendarItems",
        "vocabularyItems",
      ]);
    },
  );

  it("does not publish unapproved privacy guarantees", () => {
    const privacyCopy = JSON.stringify(landingCopy.en.privacy).toLowerCase();

    expect(privacyCopy).not.toContain("discarded");
    expect(privacyCopy).not.toContain("never sold");
    expect(privacyCopy).not.toContain("nothing else in your camera roll");
  });

  it("keeps vocabulary scanning separate from the user's word choice", () => {
    expect(landingCopy.en.modal.sourceHint).toContain("no word selected");
    expect(landingCopy.en.modal.wordsFound).toContain("none selected");
    expect(landingCopy.en.modal.vocabularyAnalysis).toContain(
      "Nothing chosen yet",
    );
  });
});
