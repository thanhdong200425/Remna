CREATE TYPE "FeedbackCategory" AS ENUM ('BUG', 'ENHANCEMENT', 'OTHER');

-- Existing feedback and older clients have no category.
ALTER TABLE "Feedback"
ADD COLUMN "category" "FeedbackCategory" NOT NULL DEFAULT 'OTHER';
