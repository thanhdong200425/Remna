ALTER TYPE "CalendarAnalysisStatus" RENAME TO "AnalysisStatus";

CREATE TYPE "AnalysisKind" AS ENUM ('CALENDAR', 'VOCABULARY');

ALTER TABLE "CalendarAnalysis" RENAME TO "Analysis";

ALTER TABLE "Analysis" RENAME CONSTRAINT "CalendarAnalysis_pkey" TO "Analysis_pkey";
ALTER TABLE "Analysis" RENAME CONSTRAINT "CalendarAnalysis_screenshotId_fkey" TO "Analysis_screenshotId_fkey";

ALTER INDEX "CalendarAnalysis_screenshotId_key" RENAME TO "Analysis_screenshotId_key";
ALTER INDEX "CalendarAnalysis_idempotencyKey_key" RENAME TO "Analysis_idempotencyKey_key";
ALTER INDEX "CalendarAnalysis_expiresAt_status_idx" RENAME TO "Analysis_expiresAt_status_idx";

ALTER TABLE "Analysis" ADD COLUMN "kind" "AnalysisKind" NOT NULL DEFAULT 'CALENDAR';
ALTER TABLE "Analysis" ALTER COLUMN "kind" DROP DEFAULT;

CREATE TABLE "VocabularyItem" (
    "id" UUID NOT NULL,
    "analysisId" UUID NOT NULL,
    "screenshotId" UUID NOT NULL,
    "term" TEXT NOT NULL,
    "definition" TEXT NOT NULL,
    "partOfSpeech" TEXT,
    "example" TEXT,
    "pronunciation" TEXT,
    "sourceSentence" TEXT,
    "createdAt" TIMESTAMPTZ(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "VocabularyItem_pkey" PRIMARY KEY ("id")
);

CREATE UNIQUE INDEX "VocabularyItem_analysisId_key" ON "VocabularyItem"("analysisId");
CREATE UNIQUE INDEX "VocabularyItem_screenshotId_key" ON "VocabularyItem"("screenshotId");
CREATE INDEX "VocabularyItem_createdAt_idx" ON "VocabularyItem"("createdAt");

ALTER TABLE "VocabularyItem"
ADD CONSTRAINT "VocabularyItem_analysisId_fkey"
FOREIGN KEY ("analysisId") REFERENCES "Analysis"("id") ON DELETE CASCADE ON UPDATE CASCADE;

ALTER TABLE "VocabularyItem"
ADD CONSTRAINT "VocabularyItem_screenshotId_fkey"
FOREIGN KEY ("screenshotId") REFERENCES "Screenshot"("id") ON DELETE CASCADE ON UPDATE CASCADE;
