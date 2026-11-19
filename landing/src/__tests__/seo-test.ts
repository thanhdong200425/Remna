import html from "../../index.html?raw";
import robots from "../../public/robots.txt?raw";
import sitemap from "../../public/sitemap.xml?raw";
import viHtml from "../../vi/index.html?raw";
import { contactEmail, siteUrl } from "../site";

// index.html, robots.txt and sitemap.xml cannot import site.ts, so they repeat the public URL.
// These tests fail when one of the copies is different.

function metaContent(attribute: "name" | "property", key: string, page = html) {
  const tag = page.match(new RegExp(`<meta\\s+${attribute}="${key}"[^>]*>`));
  const content = tag?.[0].match(/content="([^"]*)"/);
  if (!content) {
    throw new Error(`the page has no <meta ${attribute}="${key}">`);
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

describe("Vietnamese page", () => {
  const viUrl = `${siteUrl}vi/`;

  it("is in Vietnamese, so main.tsx shows the Vietnamese copy", () => {
    expect(viHtml).toContain('<html lang="vi">');
    expect(html).toContain('<html lang="en">');
    expect(metaContent("property", "og:locale", viHtml)).toBe("vi_VN");
  });

  it("has its own canonical URL and link preview URL", () => {
    expect(viHtml).toContain(`<link rel="canonical" href="${viUrl}" />`);
    expect(metaContent("property", "og:url", viHtml)).toBe(viUrl);
  });

  it("uses its own title and description in the link preview", () => {
    const title = viHtml.match(/<title>([^<]*)<\/title>/)?.[1];

    expect(title).not.toBe(html.match(/<title>([^<]*)<\/title>/)?.[1]);
    expect(metaContent("property", "og:title", viHtml)).toBe(title);
    expect(metaContent("property", "og:description", viHtml)).toBe(
      metaContent("name", "description", viHtml),
    );
    expect(metaContent("property", "og:image", viHtml)).toBe(`${siteUrl}og.png`);
  });

  // Search engines need the same three alternate links on both pages. When one page does not
  // link back, they ignore the pair.
  it.each([
    ["index.html", html],
    ["vi/index.html", viHtml],
  ])("lists both languages and the default in %s", (_name, page) => {
    expect(page).toContain(`<link rel="alternate" hreflang="en" href="${siteUrl}" />`);
    expect(page).toContain(`<link rel="alternate" hreflang="vi" href="${viUrl}" />`);
    expect(page).toContain(`<link rel="alternate" hreflang="x-default" href="${siteUrl}" />`);
  });

  it("is in sitemap.xml", () => {
    expect(sitemap).toContain(`<loc>${viUrl}</loc>`);
  });

  // The same build is served at the site root and at /Remna/ on GitHub Pages. An address that
  // starts with "/" is rewritten by Vite, so the build gets relative addresses.
  it("loads the same entry and icons as index.html", () => {
    expect(viHtml).toContain('<script type="module" src="/src/main.tsx"></script>');
    expect(viHtml).toContain('<link rel="icon" type="image/svg+xml" href="/favicon.svg" />');
  });
});
