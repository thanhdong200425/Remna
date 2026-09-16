import { StrictMode } from "react";
import { createRoot } from "react-dom/client";

import { LandingPage } from "./landing-page";

/**
 * Replaces `expo/src/app/index.web.tsx`, which mounted the same component through Expo Router and
 * set the document title with `expo-router/head`. Those two jobs now belong to `index.html` and to
 * this file, which is the whole reason the page no longer needs Expo.
 */
const container = document.getElementById("root");
if (!container) throw new Error("index.html is missing its #root element.");

createRoot(container).render(
  <StrictMode>
    <LandingPage />
  </StrictMode>,
);
