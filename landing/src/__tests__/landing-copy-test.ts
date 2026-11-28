import { KINDS } from "../kinds";
import { landingCopy } from "../landing-copy";

// The keys of a value and of everything inside it, as one sorted list. A list in the copy counts
// by its length, so two languages must also have the same number of FAQ entries and steps.
function shapeOf(value: unknown, path = ""): string[] {
  if (Array.isArray(value)) {
    return [
      `${path}[${value.length}]`,
      ...value.flatMap((item, index) => shapeOf(item, `${path}.${index}`)),
    ];
  }
  if (typeof value === "object" && value !== null) {
    return Object.entries(value).flatMap(([key, item]) =>
      shapeOf(item, `${path}.${key}`),
    );
  }
  return [path];
}

describe("landing page product boundaries", () => {
  it.each(["en", "vi"] as const)(
    "names exactly the seven kinds in %s, in the order of the app",
    (locale) => {
      const copy = landingCopy[locale];

      expect(Object.keys(copy.kinds)).toEqual([...KINDS]);
      expect(Object.keys(copy.cases.rows)).toEqual([...KINDS]);
      expect(Object.keys(copy.modal.fields)).toEqual([...KINDS]);
      for (const kind of KINDS) {
        expect(copy.demo[kind].source).not.toBe("");
      }
    },
  );

  it("sends each kind to the app that the product plan names", () => {
    expect(Object.values(landingCopy.en.kinds).map((kind) => kind.app)).toEqual(
      [
        "Calendar",
        "Anki",
        "Maps",
        "Contacts",
        "To-do app",
        "Reminder app",
        "Notes app",
      ],
    );
  });

  // Every kind the page shows works in the app since step 5. No answer may still say that
  // notes are in development.
  it("says that all seven kinds work in the current build", () => {
    const answers = landingCopy.en.privacy.faq.map(([, answer]) => answer);

    expect(
      answers.some(
        (answer) =>
          answer.includes("events, words, places, contacts, tasks, reminders and notes") &&
          answer.includes("All seven work in the current build"),
      ),
    ).toBe(true);
    expect(answers.some((answer) => answer.includes("Notes are in development"))).toBe(false);
  });

  it("has the same entries in both languages", () => {
    expect(shapeOf(landingCopy.vi).sort()).toEqual(
      shapeOf(landingCopy.en).sort(),
    );
  });

  it.each(["en", "vi"] as const)(
    "uses only made-up contact details in %s",
    (locale) => {
      const { contact } = landingCopy[locale].demo;

      // 555 01xx is the range of phone numbers kept for examples, and example.com is the domain
      // kept for examples. No real person has them.
      expect(contact.phone).toMatch(/^\+1 555 01\d\d$/);
      expect(contact.email).toMatch(/@example\.com$/);
      expect(landingCopy[locale].cases.rows.contact.detail).toBe(
        `${contact.phone} · ${contact.email}`,
      );
    },
  );

  it("does not publish unapproved privacy guarantees", () => {
    const privacyCopy = JSON.stringify(landingCopy.en.privacy).toLowerCase();

    expect(privacyCopy).not.toContain("discarded");
    expect(privacyCopy).not.toContain("never sold");
    expect(privacyCopy).not.toContain("nothing else in your camera roll");
  });

  // The privacy policy is live at /privacy/ since 2026-11-17. The home page must not still say
  // that privacy details or permission wording are not final.
  it.each(["en", "vi"] as const)("has no pre-policy privacy text in %s", (locale) => {
    const text = JSON.stringify(landingCopy[locale].privacy);

    for (const old of [
      "being finalized",
      "not a final privacy policy",
      "If storage is implemented",
      "Final permission wording",
      "đang được hoàn thiện",
      "chưa phải chính sách quyền riêng tư cuối cùng",
      "Nếu lưu trữ được triển khai",
      "Nội dung quyền truy cập cuối cùng",
    ]) {
      expect(text).not.toContain(old);
    }
    expect(landingCopy[locale].privacy.policyLink).not.toBe("");
  });

  it("keeps vocabulary scanning separate from the user's word choice", () => {
    expect(landingCopy.en.modal.sourceHint).toContain("no word selected");
    expect(landingCopy.en.modal.wordsFound).toContain("none selected");
    expect(landingCopy.en.modal.vocabularyAnalysis).toContain(
      "Nothing chosen yet",
    );
  });
});
