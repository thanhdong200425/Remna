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
      AI_PROVIDER: 'gemini',
      AI_FALLBACK_ENABLED: true,
      CLAUDE_AI_MODEL: 'claude-haiku-5-5',
      DEV_PLAN_SWITCH: false,
      EMAIL_DAILY_CAP: 90,
      GOOGLE_PLAY_PRODUCT_ID: 'remnas_pro',
      GOOGLE_AI_MODEL: 'gemini-3.5-flash-lite',
      NODE_ENV: 'development',
      PORT: 4000,
      SCAN_LIMIT_FREE_PER_WEEK: 3,
      SCAN_LIMIT_PRO_PER_WEEK: 30,
      SCREENSHOT_STORAGE_PATH: '.runtime/screenshots',
    });
  });

  it('takes the scan limits from the environment', () => {
    expect(
      validateEnvironment({
        ...required,
        SCAN_LIMIT_FREE_PER_WEEK: '5',
        SCAN_LIMIT_PRO_PER_WEEK: '50',
      }),
    ).toMatchObject({
      SCAN_LIMIT_FREE_PER_WEEK: 5,
      SCAN_LIMIT_PRO_PER_WEEK: 50,
    });
  });

  it('needs the Resend key and the sender with EMAIL_TRANSPORT=resend', () => {
    expect(() =>
      validateEnvironment({ ...required, EMAIL_TRANSPORT: 'resend' }),
    ).toThrow(/RESEND_API_KEY/);
    expect(
      validateEnvironment({
        ...required,
        NODE_ENV: 'production',
        GOOGLE_OAUTH_WEB_CLIENT_ID: 'client-id',
        EMAIL_TRANSPORT: 'resend',
        RESEND_API_KEY: 're_key',
        EMAIL_FROM: 'Remnas <login@remnas.app>',
      }),
    ).toMatchObject({ EMAIL_TRANSPORT: 'resend' });
  });

  // The route behind this flag gives a paid plan with no purchase.
  it('opens the plan switch only outside production', () => {
    expect(
      validateEnvironment({ ...required, DEV_PLAN_SWITCH: 'true' }),
    ).toMatchObject({ DEV_PLAN_SWITCH: true });
    expect(() =>
      validateEnvironment({
        ...required,
        NODE_ENV: 'production',
        GOOGLE_OAUTH_WEB_CLIENT_ID: 'client-id',
        DEV_PLAN_SWITCH: 'true',
      }),
    ).toThrow(/DEV_PLAN_SWITCH/);
  });

  it('takes the Gemini model from the environment', () => {
    expect(
      validateEnvironment({ ...required, GOOGLE_AI_MODEL: 'gemini-3.5-pro' }),
    ).toMatchObject({ GOOGLE_AI_MODEL: 'gemini-3.5-pro' });
    expect(() =>
      validateEnvironment({ ...required, GOOGLE_AI_MODEL: '' }),
    ).toThrow();
  });

  it('selects Claude and can disable fallback', () => {
    expect(
      validateEnvironment({
        ...required,
        AI_PROVIDER: 'claude',
        CLAUDE_AI_MODEL: 'claude-haiku-5-5',
        CLAUDE_API_KEY: 'test-key',
        AI_FALLBACK_ENABLED: 'false',
      }),
    ).toMatchObject({
      AI_PROVIDER: 'claude',
      AI_FALLBACK_ENABLED: false,
      CLAUDE_API_KEY: 'test-key',
    });
  });

  it.each([
    { AI_PROVIDER: 'other' },
    { AI_PROVIDER: '' },
    { AI_FALLBACK_ENABLED: 'yes' },
    { CLAUDE_AI_MODEL: '' },
    { CLAUDE_API_KEY: '' },
  ])('rejects invalid AI configuration: %p', (settings) => {
    expect(() => validateEnvironment({ ...required, ...settings })).toThrow();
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
