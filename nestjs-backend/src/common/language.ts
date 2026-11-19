import { z } from 'zod';

/**
 * The language of the app. The AI writes its own text in it, and the code
 * email uses it. An app that sends no language gets English, so an older app
 * works as before.
 */
export const appLanguageSchema = z
  .enum(['en', 'vi'], { error: 'Use "en" or "vi".' })
  .default('en');

export type AppLanguage = z.output<typeof appLanguageSchema>;
