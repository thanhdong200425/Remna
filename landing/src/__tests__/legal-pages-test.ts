import privacy from "../../public/privacy/index.html?raw";
import sitemap from "../../public/sitemap.xml?raw";
import terms from "../../public/terms/index.html?raw";
import viPrivacy from "../../public/vi/privacy/index.html?raw";
import viTerms from "../../public/vi/terms/index.html?raw";
import { contactEmail, siteUrl } from "../site";

// The privacy policy and the terms of use are plain HTML files in public/. They cannot import
// site.ts, so they repeat the public URL and the contact email. These tests fail when one of the
// copies is different. The pages in public/vi/ are Vietnamese translations of the English pages.

// The path to the delete button, in the language of the page. The Vietnamese names are the menu
// names of the app in Vietnamese.
const englishDeletionPath = /Profile → User settings → Delete\s+account/;
const vietnameseDeletionPath = /Hồ sơ → Cài đặt người dùng → Xóa\s+tài\s+khoản/;

const pages = [
  ["privacy", privacy, englishDeletionPath],
  ["terms", terms, englishDeletionPath],
  ["vi/privacy", viPrivacy, vietnameseDeletionPath],
  ["vi/terms", viTerms, vietnameseDeletionPath],
] as const;

describe.each(pages)("%s page", (slug, html, deletionPath) => {
  const isPrivacy = slug.endsWith("privacy");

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
    expect(html).toMatch(deletionPath);
  });

  // The page is served at https://remnas.app/ and at a GitHub Pages sub-path, so a link that
  // starts with "/" opens the wrong address on one of them. "../" also covers the "../../" links
  // of the Vietnamese pages.
  it("uses portable site links and only reviewed external policy links", () => {
    const providerPolicies = isPrivacy ? [
      "https://www.anthropic.com/legal/commercial-terms",
      "https://www.anthropic.com/legal/privacy",
      "https://ai.google.dev/gemini-api/terms",
      "https://ai.google.dev/gemini-api/docs/usage-policies",
      "https://support.google.com/analytics/answer/11582702?hl=en",
      "https://firebase.google.com/support/privacy",
    ] : [
      "https://support.google.com/googleplay/answer/7018481",
      "https://support.google.com/googleplay/answer/2479637",
    ];
    const links = [...html.matchAll(/(?:href|src)="([^"]*)"/g)].map((match) => match[1]);

    for (const link of links) {
      expect(
        link.startsWith("../") ||
          link.startsWith("mailto:") ||
          (isPrivacy && link === "#account-deletion") ||
          link === `${siteUrl}${slug}/` ||
          providerPolicies.includes(link),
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

describe("reviewed privacy policy", () => {
  it("has no unresolved draft content", () => {
    expect(privacy).not.toMatch(/TO DECIDE|TODO|<mark\b|\[.*?\]/i);
    expect(privacy).toContain("Last updated: 28 November 2026");
  });

  // Claude is the main AI provider and Gemini the fallback, so both must be named.
  it("discloses paid AI processing by both providers and links to their data policies", () => {
    const text = privacy.replace(/\s+/g, " ");
    expect(text).toContain("Screenshots are sent to Anthropic's Claude API");
    expect(text).toContain("is sent to Google's Gemini API instead");
    expect(text).toContain("paid, commercial versions of both APIs");
    expect(text).toContain("Anthropic does not use these inputs and responses to train its models");
    expect(privacy).toContain('href="https://www.anthropic.com/legal/commercial-terms"');
    expect(privacy).toContain('href="https://www.anthropic.com/legal/privacy"');
    expect(privacy).toContain('href="https://ai.google.dev/gemini-api/terms"');
    expect(privacy).toContain('href="https://ai.google.dev/gemini-api/docs/usage-policies"');
  });

  it("provides a prominent direct link to account deletion instructions", () => {
    expect(privacy).toContain('href="#account-deletion"');
    expect(privacy).toContain('<h2 id="account-deletion">Account and data deletion</h2>');
    expect(privacy.indexOf('href="#account-deletion"')).toBeLessThan(privacy.indexOf("Data we collect and why"));
    const deletion = privacy.slice(privacy.indexOf('<h2 id="account-deletion">'));
    expect(deletion).toContain(`mailto:${contactEmail}`);
    expect(deletion.replace(/\s+/g, " ")).toContain("from your registered email address");
  });

  it("discloses enabled Analytics and separates it from account data and advertising", () => {
    const text = privacy.replace(/\s+/g, " ");
    expect(text).toContain("Google Analytics for Firebase");
    expect(text).toContain("enabled by default in the released Android app");
    expect(text).toContain("app-instance identifier");
    expect(text).toContain("approximate location derived from IP addresses");
    expect(text).toContain("automatic purchase or subscription events");
    expect(text).toContain("We do not send screenshots, extracted text, saved item content");
    expect(text).toContain("Advertising ID collection and advertising personalization signals are disabled");
    expect(text).toContain("does not automatically delete Analytics records");
    expect(text).not.toContain("does not use analytics");
  });

  // The released app sends crash and ANR reports to Firebase Crashlytics (approved 2026-11-17).
  it("discloses Crashlytics crash reports, what they contain and how long they stay", () => {
    const text = privacy.replace(/\s+/g, " ");
    expect(text).toContain("Firebase Crashlytics collects crash and ANR");
    expect(text).toContain("stack trace and error message of the crash");
    expect(text).toContain("Crashlytics installation identifier");
    expect(text).toContain("We use these reports to find and fix crashes");
    expect(text).toContain(
      "We do not add your Remnas account ID, email address, screenshots, extracted text or saved item content to crash reports",
    );
    expect(text).toContain("Crash reporting is enabled by default in the released Android app");
    expect(text).toContain("Google Analytics for Firebase and Firebase Crashlytics");
    expect(text).toContain("Remnas does not use advertising");
    expect(text).not.toContain("does not use crash-reporting");

    const retention = text.slice(text.indexOf("How long data stays"), text.indexOf("Permissions and other apps"));
    expect(retention).toContain("Firebase Crashlytics keeps crash reports for 90 days");
    expect(retention).toContain("Deleting your Remnas account does not delete crash reports");
    expect(retention).toContain('href="https://firebase.google.com/support/privacy"');
  });

  it("keeps retention and deletion choices accessible without the app", () => {
    const text = privacy.replace(/\s+/g, " ");
    expect(text).toContain("Unsaved drafts expire after 24 hours");
    expect(text).toContain("Saved items and their screenshots stay until you delete the item or your account");
    expect(text).toContain("from your registered email address");
    expect(text).toContain("verify account ownership before deleting");
    expect(text).toContain("does not cancel a Google Play subscription");
  });

  // Google Play asks for the retention period of data that stays after deletion. The numbers come
  // from the GA4 property settings (checked 2026-11-28), the Firebase privacy page (90 days for
  // Crashlytics) and the owner's choice (30 days for an email request).
  it("states the retention periods of Analytics, crash reports and email deletion requests", () => {
    const text = privacy.replace(/\s+/g, " ");
    const retention = text.slice(text.indexOf("How long data stays"), text.indexOf("Permissions and other apps"));
    expect(retention).toContain("keeps event data for 2 months and user data for 14 months");
    expect(retention).toContain("The 14-month period starts again when new activity comes from the same app instance");
    expect(retention).not.toContain("retention settings of our Google Analytics property");

    const deletion = text.slice(text.indexOf('<h2 id="account-deletion">'));
    expect(deletion).toContain("We complete an email request within 30 days");
    expect(deletion).toContain("14 months after the last activity");
    expect(deletion).toContain("Crash reports stay for 90 days");
  });
});

describe("reviewed terms of use", () => {
  const text = terms.replace(/\s+/g, " ");

  it("has no unresolved draft content or fixed prices and trial promises", () => {
    expect(terms).not.toMatch(/TO DECIDE|TODO|<mark\b|\[.*?\]/i);
    expect(terms).not.toMatch(/\$\d|7 free days/);
    expect(text).toContain("at least 18 years old");
    expect(text).toContain("purchase screen shows the price, currency");
  });

  it("states the approved scan limits and separate subscription cancellation", () => {
    expect(text).toContain("Free plan includes 3 scans per week");
    expect(text).toContain("Remnas Pro includes 30 scans per week");
    expect(text).toContain("Monday at 00:00 UTC");
    expect(text).toContain("does not cancel your Google Play subscription");
    expect(terms).toContain('href="https://support.google.com/googleplay/answer/2479637"');
  });

  it("preserves mandatory rights and gives a way to dispute restrictions", () => {
    expect(text).toContain("do not limit any refund rights");
    expect(text).toContain("mandatory consumer rights");
    expect(text).toContain("If you believe a restriction was made in error");
  });
});

// The Vietnamese pages are translations. They must say that the English page applies, link to
// it, and keep the dates, links and commitments of the English page.
const translations = [
  ["vi/privacy", viPrivacy, privacy, "../../privacy/"],
  ["vi/terms", viTerms, terms, "../../terms/"],
] as const;

describe.each(translations)("%s translation", (_slug, html, english, englishLink) => {
  const text = html.replace(/\s+/g, " ");

  it("is a Vietnamese page that search engines do not index", () => {
    expect(html).toContain('<html lang="vi">');
    expect(html).toContain('<meta name="robots" content="noindex" />');
  });

  it("says first that the English page applies, and links to it", () => {
    const notice = "Đây là bản dịch. Nếu có khác biệt, bản tiếng Anh được áp dụng.";
    const title = html.indexOf("</h1>");

    expect(text).toContain(notice);
    expect(title).toBeGreaterThan(0);
    // The notice is the first text after the title, before the date and the policy text.
    expect(html.indexOf("Đây là bản dịch.")).toBeGreaterThan(title);
    expect(html.indexOf("Đây là bản dịch.")).toBeLessThan(html.indexOf('class="updated"'));
    expect(html).toContain(`href="${englishLink}"`);
  });

  it("has the date of the English page", () => {
    const date = english.match(/Last updated: (\d+) (\w+) (\d{4})/);
    const months = ["January", "February", "March", "April", "May", "June", "July", "August",
      "September", "October", "November", "December"];

    expect(date).not.toBeNull();
    const [, day, month, year] = date!;
    expect(text).toContain(
      `Cập nhật lần cuối: ${day} tháng ${months.indexOf(month) + 1} năm ${year}`,
    );
  });

  it("links home to the Vietnamese page and favicon two folders up", () => {
    expect(html).toContain('<a href="../">');
    expect(html).toContain('href="../../favicon.svg"');
  });

  // A translation must not add or remove a commitment. The external links point to the same
  // policies, so each link of the English page must also be on the Vietnamese page.
  it("keeps every external and email link of the English page", () => {
    const external = (page: string) =>
      [...page.matchAll(/href="((?:https:|mailto:)[^"]*)"/g)]
        .map((match) => match[1])
        .filter((link) => !link.startsWith(siteUrl));

    expect(new Set(external(html))).toEqual(new Set(external(english)));
    expect(external(html).length).toBe(external(english).length);
  });

  it("has no unresolved draft content", () => {
    expect(html).not.toMatch(/TO DECIDE|TODO|<mark\b|\[.*?\]/i);
  });
});

describe("reviewed Vietnamese privacy policy", () => {
  const text = viPrivacy.replace(/\s+/g, " ");

  it("keeps the direct link to account deletion before the data section", () => {
    expect(viPrivacy).toContain('href="#account-deletion"');
    expect(viPrivacy).toContain('<h2 id="account-deletion">Xóa tài khoản và dữ liệu</h2>');
    expect(viPrivacy.indexOf('href="#account-deletion"')).toBeLessThan(
      viPrivacy.indexOf("Dữ liệu chúng tôi thu thập và lý do"),
    );
    const deletion = viPrivacy.slice(viPrivacy.indexOf('<h2 id="account-deletion">'));
    expect(deletion).toContain(`mailto:${contactEmail}`);
    expect(deletion.replace(/\s+/g, " ")).toContain("từ địa chỉ email bạn đã đăng ký");
  });

  it("names both AI providers, Analytics and Crashlytics", () => {
    expect(text).toContain("Claude API của Anthropic");
    expect(text).toContain("Gemini API của Google");
    expect(text).toContain("Google Analytics for Firebase");
    expect(text).toContain("Firebase Crashlytics");
    expect(text).toContain("Xóa tài khoản Remnas không xóa báo cáo sự cố");
    expect(text).toContain("Firebase Crashlytics lưu báo cáo sự cố trong 90 ngày");
    expect(text).toContain("lưu dữ liệu sự kiện trong 2 tháng và dữ liệu người dùng trong 14 tháng");
    expect(text).toContain("Chúng tôi hoàn tất yêu cầu qua email trong vòng 30 ngày");
    expect(text).toContain("Bản nháp chưa lưu hết hạn sau 24 giờ");
    expect(text).toContain("Xóa tài khoản Remnas không hủy gói đăng ký Google Play");
  });
});

describe("reviewed Vietnamese terms of use", () => {
  const text = viTerms.replace(/\s+/g, " ");

  it("states the same age, scan limits and week start as the English terms", () => {
    expect(viTerms).not.toMatch(/\$\d|7 ngày miễn phí/);
    expect(text).toContain("từ đủ 18 tuổi trở lên");
    expect(text).toContain("Gói Miễn phí có 3 lượt quét mỗi tuần");
    expect(text).toContain("Remnas Pro có 30 lượt quét mỗi tuần");
    expect(text).toContain("00:00 UTC thứ Hai");
    expect(text).toContain("không hủy gói đăng ký Google Play của bạn");
  });
});
