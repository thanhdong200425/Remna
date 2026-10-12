-- Step 4 of the category work: two new kinds, task and reminder.
--
-- PostgreSQL cannot use a new enum value in the transaction that adds it, so
-- this migration only adds the values. No row has them yet.
ALTER TYPE "AnalysisKind" ADD VALUE 'TASK';
ALTER TYPE "AnalysisKind" ADD VALUE 'REMINDER';
