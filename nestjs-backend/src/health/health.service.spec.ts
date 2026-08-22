import { HealthService } from './health.service';
import { PrismaService } from '../prisma/prisma.service';

describe('HealthService', () => {
  const queryRaw = jest.fn();
  const service = new HealthService({
    $queryRaw: queryRaw,
  } as unknown as PrismaService);

  beforeEach(() => {
    queryRaw.mockReset();
  });

  it('reports ready when PostgreSQL responds', async () => {
    queryRaw.mockResolvedValue([{ '?column?': 1 }]);

    await expect(service.isDatabaseReady()).resolves.toBe(true);
  });

  it('reports not ready without leaking a database error', async () => {
    queryRaw.mockRejectedValue(new Error('private database detail'));

    await expect(service.isDatabaseReady()).resolves.toBe(false);
  });
});
