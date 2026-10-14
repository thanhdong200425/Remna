import { z } from 'zod';

const postgresUrl = z.string().refine(
  (value) => {
    try {
      const protocol = new URL(value).protocol;
      return protocol === 'postgres:' || protocol === 'postgresql:';
    } catch {
      return false;
    }
  },
  { message: 'DATABASE_URL must be a valid PostgreSQL URL' },
);

const redisUrl = z.string().refine(
  (value) => {
    try {
      const protocol = new URL(value).protocol;
      return protocol === 'redis:' || protocol === 'rediss:';
    } catch {
      return false;
    }
  },
  { message: 'REDIS_URL must be a valid Redis URL' },
);

const secret = z.string().min(32);

/** The Gemini model that reads screenshots when `GOOGLE_AI_MODEL` is not set. */
export const DEFAULT_GOOGLE_AI_MODEL = 'gemini-3.5-flash-lite';

export const environmentSchema = z
  .object({
    NODE_ENV: z
      .enum(['development', 'test', 'production'])
      .default('development'),
    PORT: z.coerce.number().int().min(1).max(65_535).default(3001),
    DATABASE_URL: postgresUrl,
    SCREENSHOT_STORAGE_PATH: z.string().min(1).default('.runtime/screenshots'),
    GOOGLE_API_KEY: z.string().min(1).optional(),
    GOOGLE_AI_MODEL: z.string().min(1).default(DEFAULT_GOOGLE_AI_MODEL),
    REDIS_URL: redisUrl,
    JWT_ACCESS_SECRET: secret,
    AUTH_HMAC_SECRET: secret,
    GOOGLE_OAUTH_WEB_CLIENT_ID: z.string().min(1).optional(),
    // Only `console` exists until an email provider is chosen.
    EMAIL_TRANSPORT: z.enum(['console']),
    EMAIL_DAILY_CAP: z.coerce.number().int().min(1).default(90),
    // Scans per week. A scan is a new screenshot or a kind switch with a result.
    SCAN_LIMIT_FREE_PER_WEEK: z.coerce.number().int().min(0).default(3),
    SCAN_LIMIT_PRO_PER_WEEK: z.coerce.number().int().min(1).default(30),
    // Opens `PUT /api/dev/plan`, which sets a plan with no purchase.
    DEV_PLAN_SWITCH: z
      .enum(['true', 'false'])
      .default('false')
      .transform((value) => value === 'true'),
  })
  .superRefine((environment, context) => {
    if (environment.JWT_ACCESS_SECRET === environment.AUTH_HMAC_SECRET) {
      context.addIssue({
        code: 'custom',
        message: 'AUTH_HMAC_SECRET must differ from JWT_ACCESS_SECRET',
        path: ['AUTH_HMAC_SECRET'],
      });
    }
    if (environment.NODE_ENV !== 'production') return;

    if (!environment.GOOGLE_OAUTH_WEB_CLIENT_ID) {
      context.addIssue({
        code: 'custom',
        message: 'GOOGLE_OAUTH_WEB_CLIENT_ID is required in production',
        path: ['GOOGLE_OAUTH_WEB_CLIENT_ID'],
      });
    }
    if (environment.DEV_PLAN_SWITCH) {
      context.addIssue({
        code: 'custom',
        message: 'DEV_PLAN_SWITCH gives a paid plan with no purchase',
        path: ['DEV_PLAN_SWITCH'],
      });
    }
    if (environment.EMAIL_TRANSPORT === 'console') {
      context.addIssue({
        code: 'custom',
        message: 'EMAIL_TRANSPORT=console prints codes to the log',
        path: ['EMAIL_TRANSPORT'],
      });
    }
  });

export type Environment = z.infer<typeof environmentSchema>;

export function validateEnvironment(
  configuration: Record<string, unknown>,
): Environment {
  return environmentSchema.parse(configuration);
}
