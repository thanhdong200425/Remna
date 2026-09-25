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

const booleanFromEnvironment = z
  .enum(['true', 'false'])
  .default('false')
  .transform((value) => value === 'true');

export const environmentSchema = z
  .object({
    NODE_ENV: z
      .enum(['development', 'test', 'production'])
      .default('development'),
    PORT: z.coerce.number().int().min(1).max(65_535).default(3001),
    DATABASE_URL: postgresUrl,
    ENABLE_UNAUTHENTICATED_PRODUCT_API: booleanFromEnvironment,
    SCREENSHOT_STORAGE_PATH: z.string().min(1).default('.runtime/screenshots'),
    GOOGLE_API_KEY: z.string().min(1).optional(),
    REDIS_URL: redisUrl,
    JWT_ACCESS_SECRET: secret,
    AUTH_HMAC_SECRET: secret,
    GOOGLE_OAUTH_WEB_CLIENT_ID: z.string().min(1).optional(),
    // Only `console` exists until an email provider is chosen.
    EMAIL_TRANSPORT: z.enum(['console']),
    EMAIL_DAILY_CAP: z.coerce.number().int().min(1).default(90),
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
    if (environment.EMAIL_TRANSPORT === 'console') {
      context.addIssue({
        code: 'custom',
        message: 'EMAIL_TRANSPORT=console prints codes to the log',
        path: ['EMAIL_TRANSPORT'],
      });
    }
    if (environment.ENABLE_UNAUTHENTICATED_PRODUCT_API) {
      context.addIssue({
        code: 'custom',
        message:
          'ENABLE_UNAUTHENTICATED_PRODUCT_API cannot be true in production',
        path: ['ENABLE_UNAUTHENTICATED_PRODUCT_API'],
      });
    }
  });

export type Environment = z.infer<typeof environmentSchema>;

export function validateEnvironment(
  configuration: Record<string, unknown>,
): Environment {
  return environmentSchema.parse(configuration);
}
