import { validateEnvironment } from './environment';

const required = {
  DATABASE_URL: 'postgresql://remna:secret@127.0.0.1:5433/remna',
  REDIS_URL: 'redis://127.0.0.1:6380',
  JWT_ACCESS_SECRET: 'j'.repeat(32),
  AUTH_HMAC_SECRET: 'h'.repeat(32),
  EMAIL_TRANSPORT: 'console',
};

describe('validateEnvironment', () => {
  it('applies development defaults and coerces numbers', () => {
    expect(validateEnvironment({ ...required, PORT: '4000' })).toEqual({
      ...required,
      EMAIL_DAILY_CAP: 90,
      GOOGLE_AI_MODEL: 'gemini-3.5-flash-lite',
      NODE_ENV: 'development',
      PORT: 4000,
      SCREENSHOT_STORAGE_PATH: '.runtime/screenshots',
    });
  });

  it('takes the Gemini model from the environment', () => {
    expect(
      validateEnvironment({ ...required, GOOGLE_AI_MODEL: 'gemini-3.5-pro' }),
    ).toMatchObject({ GOOGLE_AI_MODEL: 'gemini-3.5-pro' });
    expect(() =>
      validateEnvironment({ ...required, GOOGLE_AI_MODEL: '' }),
    ).toThrow();
  });

  it('ignores the deleted flag for unauthenticated product routes', () => {
    const environment = validateEnvironment({
      ...required,
      ENABLE_UNAUTHENTICATED_PRODUCT_API: 'true',
    });

    expect(environment).not.toHaveProperty(
      'ENABLE_UNAUTHENTICATED_PRODUCT_API',
    );
  });

  it('rejects the console email transport in production', () => {
    expect(() =>
      validateEnvironment({
        ...required,
        GOOGLE_OAUTH_WEB_CLIENT_ID: 'web-client.apps.googleusercontent.com',
        NODE_ENV: 'production',
      }),
    ).toThrow('EMAIL_TRANSPORT');
  });

  it('requires the Google web client ID in production', () => {
    expect(() =>
      validateEnvironment({ ...required, NODE_ENV: 'production' }),
    ).toThrow('GOOGLE_OAUTH_WEB_CLIENT_ID');
  });

  it('rejects the same secret for JWTs and HMACs', () => {
    expect(() =>
      validateEnvironment({
        ...required,
        AUTH_HMAC_SECRET: required.JWT_ACCESS_SECRET,
      }),
    ).toThrow('AUTH_HMAC_SECRET');
  });

  it.each([
    {},
    { ...required, DATABASE_URL: 'https://example.com/database' },
    { ...required, PORT: 'not-a-port' },
    { ...required, REDIS_URL: 'http://127.0.0.1:6380' },
    { ...required, JWT_ACCESS_SECRET: 'too-short' },
    { ...required, EMAIL_TRANSPORT: 'smtp' },
    { ...required, EMAIL_DAILY_CAP: '0' },
  ])('rejects invalid configuration: %o', (configuration) => {
    expect(() => validateEnvironment(configuration)).toThrow();
  });
});
