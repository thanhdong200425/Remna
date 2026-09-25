process.env.DATABASE_URL =
  process.env.DATABASE_URL ??
  'postgresql://remna:secret@127.0.0.1:5433/remna_test';
process.env.NODE_ENV = 'test';
process.env.PORT = process.env.PORT ?? '3001';
process.env.ENABLE_UNAUTHENTICATED_PRODUCT_API = 'false';
process.env.REDIS_URL = 'redis://127.0.0.1:6380';
process.env.JWT_ACCESS_SECRET = 'e2e-jwt-access-secret-0123456789abcdef';
process.env.AUTH_HMAC_SECRET = 'e2e-auth-hmac-secret-0123456789abcdef';
process.env.EMAIL_TRANSPORT = 'console';
