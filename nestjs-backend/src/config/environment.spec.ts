import { validateEnvironment } from './environment';

describe('validateEnvironment', () => {
  it('applies development defaults and coerces the port', () => {
    expect(
      validateEnvironment({
        DATABASE_URL: 'postgresql://remna:secret@127.0.0.1:5433/remna',
        PORT: '4000',
      }),
    ).toEqual({
      DATABASE_URL: 'postgresql://remna:secret@127.0.0.1:5433/remna',
      ENABLE_UNAUTHENTICATED_PRODUCT_API: false,
      NODE_ENV: 'development',
      PORT: 4000,
      SCREENSHOT_STORAGE_PATH: '.runtime/screenshots',
    });
  });

  it('rejects unauthenticated product routes in production', () => {
    expect(() =>
      validateEnvironment({
        DATABASE_URL: 'postgresql://remna:secret@127.0.0.1:5433/remna',
        ENABLE_UNAUTHENTICATED_PRODUCT_API: 'true',
        NODE_ENV: 'production',
      }),
    ).toThrow('ENABLE_UNAUTHENTICATED_PRODUCT_API');
  });

  it.each([
    {},
    { DATABASE_URL: 'https://example.com/database' },
    { DATABASE_URL: 'postgresql://localhost/remna', PORT: 'not-a-port' },
  ])('rejects invalid configuration: %o', (configuration) => {
    expect(() => validateEnvironment(configuration)).toThrow();
  });
});
