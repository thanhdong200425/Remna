import html from "../../index.html?raw";
import robots from "../../public/robots.txt?raw";
import sitemap from "../../public/sitemap.xml?raw";
import { contactEmail, siteUrl } from "../site";

// index.html, robots.txt and sitemap.xml cannot import site.ts, so they repeat the public URL.
// These tests fail when one of the copies is different.

function metaContent(attribute: "name" | "property", key: string) {
  const tag = html.match(new RegExp(`<meta\\s+${attribute}="${key}"[^>]*>`));
  const content = tag?.[0].match(/content="([^"]*)"/);
  if (!content) {
    throw new Error(`index.html has no <meta ${attribute}="${key}">`);
  }
  return content[1];
}

describe("public address", () => {
  it("is an https URL that ends with a slash", () => {
    expect(siteUrl).toMatch(/^https:\/\/[a-z0-9.-]+\/$/);
  });

  it("is the canonical URL and the link preview URL", () => {
    expect(html).toContain(`<link rel="canonical" href="${siteUrl}" />`);
    expect(metaContent("property", "og:url")).toBe(siteUrl);
  });

  it("is the address in robots.txt and sitemap.xml", () => {
    expect(robots).toContain(`Sitemap: ${siteUrl}sitemap.xml`);
    expect(sitemap).toContain(`<loc>${siteUrl}</loc>`);
  });

  it("gives the contact email on the same domain as the page", () => {
    expect(contactEmail.split("@")[1]).toBe(new URL(siteUrl).hostname);
  });
});

describe("link preview", () => {
  it("uses the page title and description", () => {
    const title = html.match(/<title>([^<]*)<\/title>/)?.[1];

    expect(metaContent("property", "og:title")).toBe(title);
    expect(metaContent("property", "og:description")).toBe(
      metaContent("name", "description"),
    );
  });

  it("points to the picture with a full URL, because previews do not resolve relative ones", () => {
    expect(metaContent("property", "og:image")).toBe(`${siteUrl}og.png`);
  });
});
