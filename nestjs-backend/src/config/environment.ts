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
  })
  .superRefine((environment, context) => {
    if (
      environment.NODE_ENV === 'production' &&
      environment.ENABLE_UNAUTHENTICATED_PRODUCT_API
    ) {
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
