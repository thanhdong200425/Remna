import { z } from 'zod';
import { appLanguageSchema } from '../common/language';
import { authErrors } from './auth-api.exception';

export const DEVICE_ID_HEADER = 'x-remna-device-id';

export type CodePurpose = 'signup' | 'login' | 'password_reset';

/** Trimmed and lowercase. Dots and `+tags` stay as they are. */
export const emailSchema = z
  .string({ error: 'Enter your email address.' })
  .trim()
  .toLowerCase()
  .max(254, { error: 'Enter a valid email address.' })
  .pipe(z.email({ error: 'Enter a valid email address.' }));

// Only a bound on input size. The password rules live in PasswordService so
// they can answer WEAK_PASSWORD instead of INVALID_AUTH_REQUEST.
const passwordSchema = z
  .string({ error: 'Enter your password.' })
  .min(1, { error: 'Enter your password.' })
  .max(1_024, { error: 'The password is too long.' });

const codeSchema = z
  .string({ error: 'Enter the 6-digit code.' })
  .regex(/^\d{6}$/, { error: 'Enter the 6-digit code.' });

const refreshTokenSchema = z
  .string({ error: 'The refresh token is missing.' })
  .min(1, { error: 'The refresh token is missing.' })
  .max(256, { error: 'The refresh token is invalid.' });

const deviceIdSchema = z.uuid({ error: 'Send a UUID device id.' });

export const emailCheckSchema = z.object({ email: emailSchema });

export const logInSchema = z.object({
  email: emailSchema,
  password: passwordSchema,
});

/** `language` is the language of the code email. Missing means English. */
export const signUpSchema = logInSchema.extend({
  language: appLanguageSchema,
});

export const emailCodeSchema = z.object({
  email: emailSchema,
  code: codeSchema,
});

export const codeRequestSchema = z.object({
  email: emailSchema,
  purpose: z.enum(['login', 'password_reset'], {
    error: 'Use "login" or "password_reset".',
  }),
  /** The language of the code email. Missing means English. */
  language: appLanguageSchema,
});

export const passwordResetSchema = z.object({
  email: emailSchema,
  code: codeSchema,
  newPassword: passwordSchema,
});

export const googleSignInSchema = z.object({
  idToken: z
    .string({ error: 'The Google ID token is missing.' })
    .min(1, { error: 'The Google ID token is missing.' })
    .max(4_096, { error: 'The Google ID token is invalid.' }),
});

export const refreshSchema = z.object({ refreshToken: refreshTokenSchema });

/**
 * Validates the body and the device id header together, so one answer lists
 * every invalid field. Throws INVALID_AUTH_REQUEST.
 */
export function parseAuthRequest<T extends z.ZodType<object>>(
  schema: T,
  body: unknown,
  deviceId: string | undefined,
): z.output<T> & { deviceId: string } {
  const parsedBody = schema.safeParse(body ?? {});
  const parsedDevice = deviceIdSchema.safeParse(deviceId);
  const fieldErrors: Record<string, string> = {};

  if (!parsedBody.success) {
    for (const issue of parsedBody.error.issues) {
      const field = String(issue.path[0] ?? 'body');
      fieldErrors[field] ??= issue.message;
    }
  }
  if (!parsedDevice.success) {
    fieldErrors[DEVICE_ID_HEADER] = parsedDevice.error.issues[0].message;
  }
  if (!parsedBody.success || !parsedDevice.success) {
    throw authErrors.invalidRequest(fieldErrors);
  }
  return Object.assign(parsedBody.data, { deviceId: parsedDevice.data });
}

export type AuthUserResponse = {
  id: string;
  email: string;
  hasPassword: boolean;
  hasGoogle: boolean;
  /** Null means the user set no name. */
  displayName: string | null;
};

/** `PATCH /me`. `null` removes the name. */
export const updateProfileSchema = z.object({
  displayName: z
    .string({ error: 'Enter a name.' })
    .trim()
    .min(1, { error: 'Enter a name.' })
    .max(50, { error: 'Use 50 characters or less.' })
    .nullable(),
});

export type SessionResponse = {
  accessToken: string;
  accessTokenExpiresIn: number;
  refreshToken: string;
  refreshTokenExpiresIn: number;
  user: AuthUserResponse;
};
