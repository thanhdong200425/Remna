-- Step 5 of the category work: one new kind, note.
--
-- PostgreSQL cannot use a new enum value in the transaction that adds it, so
-- this migration only adds the value. No row has it yet.
ALTER TYPE "AnalysisKind" ADD VALUE 'NOTE';
