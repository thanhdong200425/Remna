import { config } from 'dotenv';

// Integration tests use the local Redis, but in their own logical database,
// so they can flush it without touching development data.
config({ quiet: true });
const redisUrl = new URL(process.env.REDIS_URL ?? 'redis://127.0.0.1:6380');
redisUrl.pathname = '/15';
process.env.REDIS_URL = redisUrl.toString();
