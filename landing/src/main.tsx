import { StrictMode } from "react";
import { createRoot } from "react-dom/client";

import type { Locale } from "./landing-copy";
import { LandingPage } from "./landing-page";

/**
 * Replaces `expo/src/app/index.web.tsx`, which mounted the same component through Expo Router and
 * set the document title with `expo-router/head`. Those two jobs now belong to `index.html` and to
 * this file, which is the whole reason the page no longer needs Expo.
 */
const container = document.getElementById("root");
if (!container) throw new Error("index.html is missing its #root element.");

// index.html has lang="en" and vi/index.html has lang="vi". Both pages load this file, so the
// language of the text comes from the HTML page.
const initialLocale: Locale = document.documentElement.lang === "vi" ? "vi" : "en";

createRoot(container).render(
  <StrictMode>
    <LandingPage initialLocale={initialLocale} />
  </StrictMode>,
);
