import react from "@vitejs/plugin-react";
import { defineConfig } from "vite";

export default defineConfig({
  plugins: [react()],
  // GitHub Pages serves this repo at /Remna/, so every asset URL needs that prefix. It was
  // `expo.experiments.baseUrl` in app.json before, and `asset()` in landing-page.tsx reads it back
  // out of `import.meta.env.BASE_URL`. Getting it wrong does not fail the build — it 404s every
  // asset on the live site and nowhere else.
  base: "/Remna/",
  build: {
    outDir: "dist",
    emptyOutDir: true,
  },
  test: {
    // The three suites are plain logic, carried over from Jest. `globals` keeps `describe`, `it`
    // and `expect` working without touching the test files.
    globals: true,
    environment: "node",
    include: ["src/**/__tests__/**/*-test.ts"],
  },
});
