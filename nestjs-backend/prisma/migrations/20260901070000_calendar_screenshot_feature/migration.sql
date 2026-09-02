CREATE TYPE "CalendarAnalysisStatus" AS ENUM ('DRAFT', 'RESERVED', 'CONFIRMED');

CREATE TABLE "Screenshot" (
    "id" UUID NOT NULL,
    "sha256" TEXT NOT NULL,
    "mimeType" TEXT NOT NULL,
    "byteSize" INTEGER NOT NULL,
    "width" INTEGER NOT NULL,
    "height" INTEGER NOT NULL,
    "storageKey" TEXT NOT NULL,
    "accessTokenHash" TEXT NOT NULL,
    "createdAt" TIMESTAMPTZ(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "purgeAt" TIMESTAMPTZ(3),

    CONSTRAINT "Screenshot_pkey" PRIMARY KEY ("id")
);

CREATE TABLE "CalendarAnalysis" (
    "id" UUID NOT NULL,
    "screenshotId" UUID NOT NULL,
    "idempotencyKey" UUID NOT NULL,
    "status" "CalendarAnalysisStatus" NOT NULL DEFAULT 'DRAFT',
    "model" TEXT NOT NULL,
    "attemptCount" INTEGER NOT NULL,
    "draft" JSONB NOT NULL,
    "reservedDraft" JSONB,
    "createdAt" TIMESTAMPTZ(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMPTZ(3) NOT NULL,
    "expiresAt" TIMESTAMPTZ(3) NOT NULL,

    CONSTRAINT "CalendarAnalysis_pkey" PRIMARY KEY ("id")
);

CREATE TABLE "CalendarItem" (
    "id" UUID NOT NULL,
    "analysisId" UUID NOT NULL,
    "screenshotId" UUID NOT NULL,
    "title" TEXT NOT NULL,
    "startAt" TIMESTAMPTZ(3) NOT NULL,
    "endAt" TIMESTAMPTZ(3) NOT NULL,
    "timeZone" TEXT NOT NULL,
    "androidCalendarId" TEXT NOT NULL,
    "androidEventId" TEXT NOT NULL,
    "optionalFields" JSONB NOT NULL,
    "createdAt" TIMESTAMPTZ(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "CalendarItem_pkey" PRIMARY KEY ("id")
);

CREATE UNIQUE INDEX "Screenshot_sha256_key" ON "Screenshot"("sha256");
CREATE UNIQUE INDEX "Screenshot_storageKey_key" ON "Screenshot"("storageKey");
CREATE UNIQUE INDEX "Screenshot_accessTokenHash_key" ON "Screenshot"("accessTokenHash");
CREATE UNIQUE INDEX "CalendarAnalysis_screenshotId_key" ON "CalendarAnalysis"("screenshotId");
CREATE UNIQUE INDEX "CalendarAnalysis_idempotencyKey_key" ON "CalendarAnalysis"("idempotencyKey");
CREATE INDEX "CalendarAnalysis_expiresAt_status_idx" ON "CalendarAnalysis"("expiresAt", "status");
CREATE UNIQUE INDEX "CalendarItem_analysisId_key" ON "CalendarItem"("analysisId");
CREATE UNIQUE INDEX "CalendarItem_screenshotId_key" ON "CalendarItem"("screenshotId");
CREATE UNIQUE INDEX "CalendarItem_androidEventId_key" ON "CalendarItem"("androidEventId");
CREATE INDEX "CalendarItem_createdAt_idx" ON "CalendarItem"("createdAt");

ALTER TABLE "CalendarAnalysis"
ADD CONSTRAINT "CalendarAnalysis_screenshotId_fkey"
FOREIGN KEY ("screenshotId") REFERENCES "Screenshot"("id") ON DELETE CASCADE ON UPDATE CASCADE;

ALTER TABLE "CalendarItem"
ADD CONSTRAINT "CalendarItem_analysisId_fkey"
FOREIGN KEY ("analysisId") REFERENCES "CalendarAnalysis"("id") ON DELETE CASCADE ON UPDATE CASCADE;

ALTER TABLE "CalendarItem"
ADD CONSTRAINT "CalendarItem_screenshotId_fkey"
FOREIGN KEY ("screenshotId") REFERENCES "Screenshot"("id") ON DELETE CASCADE ON UPDATE CASCADE;
