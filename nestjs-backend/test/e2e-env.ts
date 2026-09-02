process.env.DATABASE_URL =
  process.env.DATABASE_URL ??
  'postgresql://remna:secret@127.0.0.1:5433/remna_test';
process.env.NODE_ENV = 'test';
process.env.PORT = process.env.PORT ?? '3001';
process.env.ENABLE_UNAUTHENTICATED_PRODUCT_API = 'false';
