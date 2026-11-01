-- Keep successful free samples separate from the weekly sample AI budget.
ALTER TABLE "ScanUsage"
ADD COLUMN "sampleAiCalls" INTEGER NOT NULL DEFAULT 0;
