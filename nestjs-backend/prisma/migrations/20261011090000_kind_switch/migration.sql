-- The user can switch a draft to another kind (step 1b).

-- "detectedKinds": every kind the AI saw in the screenshot, its own choice first.
-- "otherDrafts": the drafts of the kinds the user switched away from.
ALTER TABLE "Analysis"
ADD COLUMN "detectedKinds" "AnalysisKind"[] DEFAULT ARRAY[]::"AnalysisKind"[],
ADD COLUMN "otherDrafts" JSONB NOT NULL DEFAULT '{}';

-- Rows from before this migration: the AI chose one kind and listed no other.
UPDATE "Analysis" SET "detectedKinds" = ARRAY["kind"];
