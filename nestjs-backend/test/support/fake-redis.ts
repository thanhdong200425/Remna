/**
 * Stands in for the ioredis client so the app boots without Redis. Tests that
 * reach Redis-backed code must also replace the services that use it.
 */
export function fakeRedisClient() {
  return {
    status: 'ready',
    connect: jest.fn().mockResolvedValue(undefined),
    disconnect: jest.fn(),
    on: jest.fn(),
    defineCommand: jest.fn(),
  };
}
