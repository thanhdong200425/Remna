import {
  Global,
  Inject,
  Injectable,
  Logger,
  Module,
  type OnApplicationBootstrap,
  type OnApplicationShutdown,
} from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { Redis } from 'ioredis';

export const REDIS_CLIENT = Symbol('REDIS_CLIENT');

const ERROR_LOG_INTERVAL_MS = 60_000;

/**
 * Commands fail at once while Redis is down (`enableOfflineQueue: false`), so
 * auth routes can answer 503 quickly instead of waiting. ioredis keeps trying
 * to reconnect in the background.
 */
export function createRedisClient(url: string): Redis {
  const logger = new Logger('Redis');
  const client = new Redis(url, {
    lazyConnect: true,
    enableOfflineQueue: false,
    maxRetriesPerRequest: 1,
  });
  let lastErrorLog = 0;

  client.on('error', (error: Error) => {
    const now = Date.now();
    if (now - lastErrorLog < ERROR_LOG_INTERVAL_MS) return;
    lastErrorLog = now;
    logger.warn(`Redis connection error: ${error.message}`);
  });

  return client;
}

@Injectable()
class RedisConnection implements OnApplicationBootstrap, OnApplicationShutdown {
  private readonly logger = new Logger('Redis');

  constructor(@Inject(REDIS_CLIENT) private readonly client: Redis) {}

  onApplicationBootstrap(): void {
    // Do not block startup: auth and AI-backed word lookups fail closed without Redis.
    this.client.connect().catch(() => {
      this.logger.warn(
        'Redis is not reachable yet; dependent routes answer 503',
      );
    });
  }

  onApplicationShutdown(): void {
    this.client.disconnect();
  }
}

@Global()
@Module({
  providers: [
    {
      provide: REDIS_CLIENT,
      inject: [ConfigService],
      useFactory: (config: ConfigService) =>
        createRedisClient(config.getOrThrow<string>('REDIS_URL')),
    },
    RedisConnection,
  ],
  exports: [REDIS_CLIENT],
})
export class RedisModule {}
