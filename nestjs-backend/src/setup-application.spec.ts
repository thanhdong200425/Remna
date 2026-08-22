import { isSwaggerEnabled } from './setup-application';

describe('isSwaggerEnabled', () => {
  it.each(['development', 'test'])('enables Swagger in %s', (environment) => {
    expect(isSwaggerEnabled(environment)).toBe(true);
  });

  it('disables Swagger in production', () => {
    expect(isSwaggerEnabled('production')).toBe(false);
  });
});
