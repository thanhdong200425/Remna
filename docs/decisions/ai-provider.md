# AI provider: Claude main, Gemini fallback

- Decided: 2026-11-17 (eval choice 2026-11-19)
- Related: `subscription.md` (cost per scan)

## Decision (2026-11-17, after the evals)

- Claude (`claude-haiku-5-5`) is the main provider.
- Gemini (`gemini-3.5-flash-lite`) is the fallback.
- Why: the user wants Claude first. The privacy page and the server order matter for real screenshots.

## PR #17 (branch `feature/claude-provider`, merged 2026-11-17)

- The user's own AI provider change: `AI_PROVIDER`, `AI_FALLBACK_ENABLED`, `claude-analysis.provider.ts`.
- Fixes added on top:
  - A forced tool call with thinking off. Native JSON schema output answers 400 above 16 nullable/union fields, and the extraction schema has 32.
  - The raw tool input is validated with Zod after `dropUnknownReviewFields`.
  - A Claude refusal (`AiRefusalError`) can fall back to the other provider.
  - A 1.5 s wait before a same-provider retry after a provider error (`SAME_PROVIDER_RETRY_DELAY_MS`). No wait for invalid output.
- `.env.example` and the staging runbook set `AI_PROVIDER=claude`.
  - The code default stays `gemini` on purpose, so a server without `CLAUDE_API_KEY` does not break after a deploy.
- The privacy page names Anthropic and Gemini (dated 17 November 2026). `legal-pages-test.ts` allows the two Anthropic links.

## Go-live (2026-11-17)

- The user merged PR #17, set the key and `AI_PROVIDER=claude` on the server, and deployed.
- pm2 logs showed `aiProvider: 'claude'` calls: about 8,300 input and 700–1,200 output tokens on a real screenshot.
- The newest `Analysis.model` is `claude-haiku-5-5`.
- Older rows show the server's Gemini model is `gemini-3.1-flash-lite` (the eval used 3.5).
- Play Console Data safety: unknown whether the user updated it for the AI providers (see `play-store-listing.md`, which covers the Data safety draft of 2026-11-27).

## PR #18 (branch `feature/ai-provider-startup-log`, merged 2026-11-17)

- `onApplicationBootstrap` logs `AI provider: claude (claude-haiku-5-5), fallback: gemini (...)`.
- Check: `pm2 logs remnas-api --lines 50 --nostream | grep 'AI provider'`.

## Cost

- About $0.001 per Claude call.
- One full `yarn eval:kinds` run costs about $0.13 to $0.15 (about 125 to 130 calls, Claude Haiku 5.5).
- 2026-11-19: the user chose to run the eval with Gemini and check Claude on production only, because a Claude eval run costs too much for their small credit.
  - Full eval: `AI_PROVIDER=gemini AI_FALLBACK_ENABLED=false yarn eval:kinds` in `nestjs-backend/`.
  - A report from this must say that the number measures Gemini, not the production model (Claude).

## Eval results (2026-11-16, synthetic screenshots, fallback off)

- Gemini: chosen 63/64, kinds seen 48/64 (adds extra `note` / `task`), forced 28/32.
  - 5 rows were lost to HTTP 503 (free-tier key).
  - 2,673 input and 281 output tokens per call.
- Claude before the review-field fix: chosen 60 and 62/64, seen 52 and 54/64, forced 29 and 28/32.
  - Rows were lost to the `needsReviewFields` bug.
  - 5,769 input and 791 output tokens per call.
- Claude after the fix: the user stopped the run at 45 of about 130 calls (0 errors). No final score.
- 2026-11-20: Gemini full eval on the PR #20 code (Vietnamese): chosen 67/67, forced 31/32, 3 vi cases pass. The eval was not run again after the PR #21 prompt change.

## Notes

- Never set `AI_PROVIDER=claude` on a server before `CLAUDE_API_KEY` is there.
- Keep the privacy page in sync with the providers.
- Compare any model change with `yarn eval:kinds` against the numbers above.
- Count provider errors (503, 429) apart from wrong answers when you compare models.
