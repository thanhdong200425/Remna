-- Word lookup has its own weekly budget; it never consumes a screenshot scan.
ALTER TABLE "ScanUsage"
ADD COLUMN "wordLookupCalls" INTEGER NOT NULL DEFAULT 0;
