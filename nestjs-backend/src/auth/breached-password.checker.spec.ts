import { createHash } from 'node:crypto';
import { BreachedPasswordChecker } from './breached-password.checker';

describe(BreachedPasswordChecker.name, () => {
  const checker = new BreachedPasswordChecker();
  const fetchMock = jest.fn();
  const hash = createHash('sha1')
    .update('password123')
    .digest('hex')
    .toUpperCase();
  const prefix = hash.slice(0, 5);
  const suffix = hash.slice(5);

  beforeAll(() => {
    global.fetch = fetchMock;
  });

  beforeEach(() => {
    fetchMock.mockReset();
  });

  function answer(body: string, status = 200) {
    fetchMock.mockResolvedValue(new Response(body, { status }));
  }

  it('sends only the 5-character prefix, with padding', async () => {
    answer(`${suffix}:12\r\nABC:1`);

    await expect(checker.isBreached('password123')).resolves.toBe(true);

    const [url, init] = fetchMock.mock.calls[0] as [string, RequestInit];
    expect(url).toBe(`https://api.pwnedpasswords.com/range/${prefix}`);
    expect(init.headers).toMatchObject({ 'Add-Padding': 'true' });
    expect(url).not.toContain(suffix);
  });

  it('ignores padding lines with a count of 0', async () => {
    answer(`${suffix}:0\r\nABC:3`);

    await expect(checker.isBreached('password123')).resolves.toBe(false);
  });

  it.each([
    ['a network error', () => fetchMock.mockRejectedValue(new Error('down'))],
    ['an error status', () => answer('', 503)],
  ])('allows the password on %s (fail open)', async (_, arrange) => {
    arrange();

    await expect(checker.isBreached('password123')).resolves.toBe(false);
  });
});
