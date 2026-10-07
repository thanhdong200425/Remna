// The Google Apps Script web app that stores waitlist emails. Setup: landing/waitlist-sheet/README.md.
// This URL is not a secret: every visitor's browser calls it. An empty value means the script is
// not deployed yet, and the form then shows the failure message, never a false success.
export const waitlistEndpoint = "";

export type WaitlistVariant = "general" | "parents";
export type WaitlistResult = "saved" | "failed";

const waitlistVariants: readonly WaitlistVariant[] = ["general", "parents"];
const maxEmailLength = 254;
const requestTimeoutMs = 10_000;

// Keep this rule the same as `isValidEmail` in landing/waitlist-sheet/Code.gs. A leading "=", "+"
// or "-" is rejected because a spreadsheet reads such a cell as a formula.
export function isValidWaitlistEmail(email: string) {
  const trimmed = email.trim();
  return (
    trimmed.length <= maxEmailLength &&
    /^[^\s@=+-][^\s@]*@[^\s@]+\.[^\s@]+$/.test(trimmed)
  );
}

// Each marketing video links to one page version, for example `?v=parents`. An unknown or missing
// value counts as the general page.
export function waitlistVariantFrom(search: string): WaitlistVariant {
  const value = new URLSearchParams(search).get("v");
  return waitlistVariants.find((variant) => variant === value) ?? "general";
}

export async function submitWaitlistEmail(
  email: string,
  variant: WaitlistVariant,
  endpoint: string = waitlistEndpoint,
  fetchImpl: typeof fetch = fetch,
): Promise<WaitlistResult> {
  if (!endpoint) {
    return "failed";
  }
  try {
    const response = await fetchImpl(endpoint, {
      method: "POST",
      // text/plain keeps this a "simple" CORS request. application/json would make the browser
      // send a preflight (OPTIONS) request first, and Apps Script cannot answer that.
      headers: { "Content-Type": "text/plain;charset=utf-8" },
      body: JSON.stringify({ email: email.trim().toLowerCase(), variant }),
      signal: AbortSignal.timeout(requestTimeoutMs),
    });
    if (!response.ok) {
      return "failed";
    }
    const result: unknown = await response.json();
    return isSavedResponse(result) ? "saved" : "failed";
  } catch {
    return "failed";
  }
}

function isSavedResponse(result: unknown) {
  return (
    typeof result === "object" &&
    result !== null &&
    "ok" in result &&
    result.ok === true
  );
}
