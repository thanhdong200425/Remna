-- Step 3 of the category work: two new kinds, place and contact.
--
-- PostgreSQL cannot use a new enum value in the transaction that adds it, so
-- this migration only adds the values. No row has them yet.
ALTER TYPE "AnalysisKind" ADD VALUE 'PLACE';
ALTER TYPE "AnalysisKind" ADD VALUE 'CONTACT';
