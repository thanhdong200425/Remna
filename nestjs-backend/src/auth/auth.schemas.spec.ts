import { AuthApiException } from './auth-api.exception';
import {
  codeRequestSchema,
  emailCodeSchema,
  parseAuthRequest,
  signUpSchema,
} from './auth.schemas';

const deviceId = '1b4e28ba-2fa1-41d2-883f-0e9a1b2c3d4e';

function fieldErrorsOf(run: () => unknown): Record<string, string> {
  try {
    run();
  } catch (error) {
    if (
      error instanceof AuthApiException &&
      error.code === 'INVALID_AUTH_REQUEST'
    ) {
      return error.details.fieldErrors ?? {};
    }
    throw error;
  }
  throw new Error('no failure');
}

describe(parseAuthRequest.name, () => {
  it('trims and lowercases the email, and keeps dots and +tags', () => {
    expect(
      parseAuthRequest(
        signUpSchema,
        { email: '  An.Nguyen+Remna@Example.COM ', password: 'x' },
        deviceId,
      ),
    ).toEqual({
      email: 'an.nguyen+remna@example.com',
      password: 'x',
      language: 'en',
      deviceId,
    });
  });

  it('keeps the email language of a sign-up and a code request', () => {
    expect(
      parseAuthRequest(
        signUpSchema,
        { email: 'an@example.com', password: 'x', language: 'vi' },
        deviceId,
      ),
    ).toMatchObject({ language: 'vi' });
    expect(
      parseAuthRequest(
        codeRequestSchema,
        { email: 'an@example.com', purpose: 'login' },
        deviceId,
      ),
    ).toMatchObject({ language: 'en' });
    expect(
      fieldErrorsOf(() =>
        parseAuthRequest(
          codeRequestSchema,
          { email: 'an@example.com', purpose: 'login', language: 'fr' },
          deviceId,
        ),
      ),
    ).toEqual({ language: 'Use "en" or "vi".' });
  });

  it('lists every invalid field and the device header in one answer', () => {
    expect(
      fieldErrorsOf(() =>
        parseAuthRequest(
          emailCodeSchema,
          { email: 'nope', code: '12a456' },
          undefined,
        ),
      ),
    ).toEqual({
      email: 'Enter a valid email address.',
      code: 'Enter the 6-digit code.',
      'x-remna-device-id': 'Send a UUID device id.',
    });
  });

  it('rejects an email longer than 254 characters', () => {
    const email = `${'a'.repeat(250)}@example.com`;

    expect(
      fieldErrorsOf(() =>
        parseAuthRequest(
          codeRequestSchema,
          { email, purpose: 'login' },
          deviceId,
        ),
      ),
    ).toEqual({ email: 'Enter a valid email address.' });
  });

  it('allows only the login and password_reset code purposes', () => {
    expect(
      fieldErrorsOf(() =>
        parseAuthRequest(
          codeRequestSchema,
          { email: 'an@example.com', purpose: 'signup' },
          deviceId,
        ),
      ),
    ).toEqual({ purpose: 'Use "login" or "password_reset".' });
  });

  it('answers for a missing body', () => {
    expect(
      Object.keys(
        fieldErrorsOf(() =>
          parseAuthRequest(signUpSchema, undefined, deviceId),
        ),
      ),
    ).toEqual(['email', 'password']);
  });
});
