-- Every product row gets an owner (auth contract, rollout step 3).

-- The rows from before this migration have no owner, and nothing says whose
-- they are. They are development data, and the contract says to delete them.
-- "Analysis" and "Item" rows go with their screenshot (ON DELETE CASCADE).
-- The screenshot files are not deleted here: delete the files in
-- SCREENSHOT_STORAGE_PATH by hand.
DELETE FROM "Screenshot";

ALTER TABLE "Screenshot" ADD COLUMN "userId" UUID NOT NULL;
ALTER TABLE "Analysis" ADD COLUMN "userId" UUID NOT NULL;
ALTER TABLE "Item" ADD COLUMN "userId" UUID NOT NULL;

ALTER TABLE "Screenshot"
ADD CONSTRAINT "Screenshot_userId_fkey"
FOREIGN KEY ("userId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;

ALTER TABLE "Analysis"
ADD CONSTRAINT "Analysis_userId_fkey"
FOREIGN KEY ("userId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;

ALTER TABLE "Item"
ADD CONSTRAINT "Item_userId_fkey"
FOREIGN KEY ("userId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- The unique keys become per user. Before this, the same image or the same
-- idempotency key from a second user matched the first user's row.
DROP INDEX "Screenshot_sha256_key";
CREATE UNIQUE INDEX "Screenshot_userId_sha256_key" ON "Screenshot"("userId", "sha256");

DROP INDEX "Analysis_idempotencyKey_key";
CREATE UNIQUE INDEX "Analysis_userId_idempotencyKey_key" ON "Analysis"("userId", "idempotencyKey");

DROP INDEX "Item_kind_externalId_key";
CREATE UNIQUE INDEX "Item_userId_kind_externalId_key" ON "Item"("userId", "kind", "externalId");

-- The list of one user's items, newest first.
DROP INDEX "Item_createdAt_idx";
CREATE INDEX "Item_userId_createdAt_idx" ON "Item"("userId", "createdAt");
