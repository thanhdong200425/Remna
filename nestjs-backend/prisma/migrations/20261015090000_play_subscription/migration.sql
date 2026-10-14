-- Google Play subscriptions of Remnas Pro.

-- One row per purchase token. Google is the source: the server reads the
-- purchase from the Google Play Developer API and stores a copy here.
-- "User"."plan" is PRO while the user has a row that is paid.
CREATE TYPE "PlaySubscriptionState" AS ENUM ('PENDING', 'ACTIVE', 'IN_GRACE_PERIOD', 'ON_HOLD', 'PAUSED', 'CANCELED', 'EXPIRED');

CREATE TABLE "PlaySubscription" (
    "id" UUID NOT NULL,
    "userId" UUID NOT NULL,
    "purchaseToken" TEXT NOT NULL,
    "productId" TEXT NOT NULL,
    "basePlanId" TEXT NOT NULL,
    "state" "PlaySubscriptionState" NOT NULL,
    "expiresAt" TIMESTAMPTZ(3),
    "autoRenewing" BOOLEAN NOT NULL,
    "acknowledged" BOOLEAN NOT NULL DEFAULT false,
    "checkedAt" TIMESTAMPTZ(3) NOT NULL,
    "createdAt" TIMESTAMPTZ(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMPTZ(3) NOT NULL,

    CONSTRAINT "PlaySubscription_pkey" PRIMARY KEY ("id")
);

CREATE UNIQUE INDEX "PlaySubscription_purchaseToken_key" ON "PlaySubscription"("purchaseToken");
CREATE INDEX "PlaySubscription_userId_idx" ON "PlaySubscription"("userId");
CREATE INDEX "PlaySubscription_expiresAt_idx" ON "PlaySubscription"("expiresAt");

ALTER TABLE "PlaySubscription"
ADD CONSTRAINT "PlaySubscription_userId_fkey"
FOREIGN KEY ("userId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;
