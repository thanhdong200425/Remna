import privacy from "../../public/privacy/index.html?raw";
import sitemap from "../../public/sitemap.xml?raw";
import terms from "../../public/terms/index.html?raw";
import { contactEmail, siteUrl } from "../site";

// The privacy policy and the terms of use are plain HTML files in public/. They cannot import
// site.ts, so they repeat the public URL and the contact email. These tests fail when one of the
// copies is different.

const pages = [
  ["privacy", privacy],
  ["terms", terms],
] as const;

describe.each(pages)("%s page", (slug, html) => {
  it("is a full HTML page with a title", () => {
    expect(html.toLowerCase().startsWith("<!doctype html>")).toBe(true);
    expect(html).toContain('<meta charset="UTF-8" />');
    expect(html).toContain('<meta name="viewport"');
    expect(html).toMatch(/<title>[^<]+<\/title>/);
  });

  it("has its own canonical URL", () => {
    expect(html).toContain(`<link rel="canonical" href="${siteUrl}${slug}/" />`);
  });

  // The page has open points. Search engines get it after the review.
  it("stays out of search engines and the sitemap while it has an open point", () => {
    if (!html.includes("[TO DECIDE")) return;
    expect(html).toContain('<meta name="robots" content="noindex" />');
    expect(sitemap).not.toContain(`<loc>${siteUrl}${slug}/</loc>`);
  });

  it("gives the contact email of site.ts", () => {
    expect(html).toContain(`mailto:${contactEmail}`);
  });

  it("says how to delete the account", () => {
    expect(html).toMatch(/Profile → User settings → Delete\s+account/);
  });

  // The page is served at https://remnas.app/ and at a GitHub Pages sub-path, so a link that
  // starts with "/" opens the wrong address on one of them.
  it("uses only relative links, a mail link, or its own canonical URL", () => {
    const links = [...html.matchAll(/(?:href|src)="([^"]*)"/g)].map((match) => match[1]);

    for (const link of links) {
      expect(
        link.startsWith("../") ||
          link.startsWith("mailto:") ||
          link === `${siteUrl}${slug}/`,
      ).toBe(true);
    }
  });

  it("loads no script and no external font", () => {
    expect(html).not.toContain("<script");
    expect(html).not.toContain("@import");
    expect(html).not.toContain("fonts.googleapis.com");
  });

  // The same three phrases that landing-copy-test.ts forbids in the privacy section.
  it("does not publish unapproved privacy guarantees", () => {
    const text = html.toLowerCase();

    expect(text).not.toContain("discarded");
    expect(text).not.toContain("never sold");
    expect(text).not.toContain("nothing else in your camera roll");
  });
});
