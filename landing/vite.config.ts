import react from "@vitejs/plugin-react";
import { defineConfig } from "vite";

export default defineConfig({
  plugins: [react()],
  // The page is served from two places: https://remnas.app/ (the root) and GitHub Pages at /Remna/.
  // A relative base makes every asset URL relative to the page, so one build works in both.
  // vi/index.html is one folder deeper, and Vite writes "../assets/…" for it.
  // A wrong base does not fail the build: the page loads, every asset returns 404, and the screen
  // stays empty. That happened on remnas.app while this was "/Remna/".
  base: "./",
  build: {
    outDir: "dist",
    emptyOutDir: true,
    // Two pages: English at the root and Vietnamese in vi/. Both load src/main.tsx, which reads
    // the language from <html lang>. `node:path` is not used, because the project has no Node
    // types and strict tsc would fail.
    rollupOptions: {
      input: {
        main: decodeURIComponent(new URL("./index.html", import.meta.url).pathname),
        vi: decodeURIComponent(new URL("./vi/index.html", import.meta.url).pathname),
      },
    },
  },
  test: {
    // The three suites are plain logic, carried over from Jest. `globals` keeps `describe`, `it`
    // and `expect` working without touching the test files.
    globals: true,
    environment: "node",
    include: ["src/**/__tests__/**/*-test.ts"],
    // Vitest replaces every CSS import with an empty string by default. brand-test.ts reads the
    // stylesheet as text (`?raw`) to compare its brand colours with the Android app, so this one
    // file must keep its content.
    css: { include: [/landing-page\.css/] },
  },
});
