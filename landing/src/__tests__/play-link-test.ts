import { landingCopy } from "../landing-copy";
import { playPackage, playStoreUrl } from "../play-link";

// The referrer of a Play link, decoded back into its UTM values.
function referrerOf(link: string): Record<string, string> {
  const url = new URL(link);
  return Object.fromEntries(new URLSearchParams(url.searchParams.get("referrer") ?? ""));
}

describe("playStoreUrl", () => {
  it("opens the release app listing on Google Play", () => {
    const url = new URL(playStoreUrl("hero", "en"));

    expect(url.origin + url.pathname).toBe("https://play.google.com/store/apps/details");
    expect(url.searchParams.get("id")).toBe(playPackage);
    expect(playPackage).toBe("com.dong.remnas");
  });

  it.each([
    ["header", "en", "header_en"],
    ["hero", "en", "hero_en"],
    ["final", "en", "final_en"],
    ["header", "vi", "header_vi"],
    ["hero", "vi", "hero_vi"],
    ["final", "vi", "final_vi"],
  ] as const)("names the %s button in %s as %s", (placement, locale, button) => {
    expect(referrerOf(playStoreUrl(placement, locale))).toEqual({
      utm_source: "landing",
      utm_medium: "website",
      utm_campaign: button,
      utm_content: button,
    });
  });

  // Play reads campaign data only from `referrer`. Its "=" and "&" must be encoded, or Play reads
  // utm_medium and the rest as separate parameters of the store URL.
  it("puts the UTM only inside an encoded referrer parameter", () => {
    const link = playStoreUrl("final", "vi");

    expect(link).toContain("referrer=utm_source%3Dlanding%26utm_medium%3Dwebsite");
    expect([...new URL(link).searchParams.keys()]).toEqual(["id", "referrer"]);
  });

  it("passes on the UTM of the page link and keeps the button in utm_content", () => {
    const link = playStoreUrl(
      "hero",
      "en",
      "?utm_source=tiktok&utm_medium=video&utm_campaign=ep1",
    );

    expect(referrerOf(link)).toEqual({
      utm_source: "tiktok",
      utm_medium: "video",
      utm_campaign: "ep1",
      utm_content: "hero_en",
    });
  });

  it("uses the button as the campaign when the page link has only a source", () => {
    expect(referrerOf(playStoreUrl("final", "vi", "?utm_source=tiktok"))).toEqual({
      utm_source: "tiktok",
      utm_campaign: "final_vi",
      utm_content: "final_vi",
    });
  });

  it("ignores a medium or campaign that comes without a source", () => {
    expect(referrerOf(playStoreUrl("hero", "en", "?utm_campaign=ep1"))).toEqual({
      utm_source: "landing",
      utm_medium: "website",
      utm_campaign: "hero_en",
      utm_content: "hero_en",
    });
  });

  it.each([
    "?utm_source=a%26b%3Dc",
    "?utm_source=hello%20world",
    `?utm_source=${"x".repeat(101)}`,
    "?utm_source=",
  ])("does not pass on an unsafe source (%s)", (search) => {
    expect(referrerOf(playStoreUrl("hero", "en", search)).utm_source).toBe("landing");
  });

  it("drops an unsafe medium or campaign but keeps a safe source", () => {
    expect(
      referrerOf(
        playStoreUrl("header", "en", "?utm_source=tiktok&utm_medium=a%26b&utm_campaign=%3Cx%3E"),
      ),
    ).toEqual({
      utm_source: "tiktok",
      utm_campaign: "header_en",
      utm_content: "header_en",
    });
  });
});

describe("landing copy after the Play launch", () => {
  it.each(["en", "vi"] as const)("has no waitlist text in %s", (locale) => {
    const text = JSON.stringify(landingCopy[locale]).toLowerCase();

    expect(text).not.toContain("waitlist");
    expect(text).not.toContain("danh sách chờ");
    expect(text).toContain("google play");
  });

  // The app is on Play and has English and Vietnamese. No FAQ answer may still say that the
  // launch or the languages are not decided.
  it.each(["en", "vi"] as const)("has no pre-launch FAQ answer in %s", (locale) => {
    const answers = landingCopy[locale].privacy.faq.map(([, answer]) => answer).join(" ");

    for (const old of ["not been finalized", "English-first", "chưa được chốt", "ưu tiên tiếng Anh"]) {
      expect(answers).not.toContain(old);
    }
    expect(answers).toContain("Google Play");
  });

  it("names both app languages in the FAQ", () => {
    expect(landingCopy.en.privacy.faq.some(([, a]) => a.includes("English and Vietnamese"))).toBe(true);
    expect(landingCopy.vi.privacy.faq.some(([, a]) => a.includes("tiếng Anh và tiếng Việt"))).toBe(true);
  });
});
