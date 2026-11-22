import type { Locale } from "./landing-copy";

// The release app on Google Play. The debug build has another package and is not on Play.
export const playPackage = "com.dong.remnas";

// The three buttons that open Google Play. Each one has its own campaign name, so Play Console
// and Firebase show which button and which language brought an install.
export type PlayPlacement = "header" | "hero" | "final";

type Utm = {
  utm_source: string;
  utm_medium?: string;
  utm_campaign: string;
  utm_content: string;
};

// A value from the visitor's URL goes into the Play link. Only short plain values are kept, so a
// crafted link cannot put arbitrary text into the referrer.
const safeUtmValue = /^[A-Za-z0-9._-]{1,100}$/;

function utmFrom(params: URLSearchParams, key: string): string | undefined {
  const value = params.get(key);
  return value !== null && safeUtmValue.test(value) ? value : undefined;
}

/**
 * The Google Play link of one button.
 *
 * - Without UTM on the page URL: utm_source=landing, utm_medium=website, utm_campaign=<button>_<locale>.
 * - With a valid utm_source on the page URL (for example a TikTok video link), that source, its
 *   medium and its campaign are passed on. A missing campaign falls back to the button name.
 * - utm_content is always the button name, so both cases still show which button was used.
 *
 * Google Play reads campaign data only from the `referrer` parameter. A plain `utm_source` on the
 * Play URL opens the listing but is not reported to Play Console or to the app.
 */
export function playStoreUrl(
  placement: PlayPlacement,
  locale: Locale,
  pageSearch = "",
): string {
  const button = `${placement}_${locale}`;
  const page = new URLSearchParams(pageSearch);
  const incomingSource = utmFrom(page, "utm_source");

  const utm: Utm = incomingSource
    ? {
        utm_source: incomingSource,
        utm_medium: utmFrom(page, "utm_medium"),
        utm_campaign: utmFrom(page, "utm_campaign") ?? button,
        utm_content: button,
      }
    : {
        utm_source: "landing",
        utm_medium: "website",
        utm_campaign: button,
        utm_content: button,
      };

  const referrer = new URLSearchParams();
  for (const [key, value] of Object.entries(utm)) {
    if (value !== undefined) referrer.set(key, value);
  }

  const url = new URL("https://play.google.com/store/apps/details");
  url.searchParams.set("id", playPackage);
  // searchParams encodes "=" and "&" of the referrer as %3D and %26, which is the form Play needs.
  url.searchParams.set("referrer", referrer.toString());
  return url.toString();
}
