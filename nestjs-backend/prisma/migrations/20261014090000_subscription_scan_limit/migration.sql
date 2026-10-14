-- The paid plan and the weekly scan limit.

-- "plan": FREE until a purchase is checked. It sets the weekly scan limit.
-- "displayName": optional name on the Profile.
-- "sampleScansUsed": onboarding sample scans that did not count as a scan.
CREATE TYPE "Plan" AS ENUM ('FREE', 'PRO');

ALTER TABLE "User" ADD COLUMN "displayName" TEXT;
ALTER TABLE "User" ADD COLUMN "plan" "Plan" NOT NULL DEFAULT 'FREE';
ALTER TABLE "User" ADD COLUMN "sampleScansUsed" INTEGER NOT NULL DEFAULT 0;

-- "sample": the analysis of a free onboarding sample. A kind switch on it is
-- free too.
ALTER TABLE "Analysis" ADD COLUMN "sample" BOOLEAN NOT NULL DEFAULT false;

-- One row per user and week. The week starts on Monday 00:00 UTC.
-- PostgreSQL and not Redis: Redis keeps nothing after a restart here.
CREATE TABLE "ScanUsage" (
    "userId" UUID NOT NULL,
    "weekStart" DATE NOT NULL,
    "used" INTEGER NOT NULL DEFAULT 0,
    "aiCalls" INTEGER NOT NULL DEFAULT 0,

    CONSTRAINT "ScanUsage_pkey" PRIMARY KEY ("userId","weekStart")
);

ALTER TABLE "ScanUsage"
ADD CONSTRAINT "ScanUsage_userId_fkey"
FOREIGN KEY ("userId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- Messages from the Help & feedback form.
CREATE TABLE "Feedback" (
    "id" UUID NOT NULL,
    "userId" UUID NOT NULL,
    "message" TEXT NOT NULL,
    "appVersion" TEXT,
    "osVersion" TEXT,
    "createdAt" TIMESTAMPTZ(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "Feedback_pkey" PRIMARY KEY ("id")
);

CREATE INDEX "Feedback_userId_createdAt_idx" ON "Feedback"("userId", "createdAt");

ALTER TABLE "Feedback"
ADD CONSTRAINT "Feedback_userId_fkey"
FOREIGN KEY ("userId") REFERENCES "User"("id") ON DELETE CASCADE ON UPDATE CASCADE;
