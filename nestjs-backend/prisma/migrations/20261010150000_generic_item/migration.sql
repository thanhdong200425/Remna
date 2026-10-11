-- One table for confirmed items of every kind. The order matters: create,
-- copy, then drop. Prisma generates the drops first, which would lose every
-- saved item.

CREATE TABLE "Item" (
    "id" UUID NOT NULL,
    "kind" "AnalysisKind" NOT NULL,
    "analysisId" UUID NOT NULL,
    "screenshotId" UUID NOT NULL,
    "payload" JSONB NOT NULL,
    "payloadVersion" INTEGER NOT NULL DEFAULT 1,
    "externalId" TEXT,
    "createdAt" TIMESTAMPTZ(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "Item_pkey" PRIMARY KEY ("id")
);

CREATE UNIQUE INDEX "Item_analysisId_key" ON "Item"("analysisId");
CREATE UNIQUE INDEX "Item_screenshotId_key" ON "Item"("screenshotId");
CREATE INDEX "Item_createdAt_idx" ON "Item"("createdAt");
CREATE UNIQUE INDEX "Item_kind_externalId_key" ON "Item"("kind", "externalId");

ALTER TABLE "Item"
ADD CONSTRAINT "Item_analysisId_fkey"
FOREIGN KEY ("analysisId") REFERENCES "Analysis"("id") ON DELETE CASCADE ON UPDATE CASCADE;

ALTER TABLE "Item"
ADD CONSTRAINT "Item_screenshotId_fkey"
FOREIGN KEY ("screenshotId") REFERENCES "Screenshot"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- Rows keep their id, so saved items and their screenshot routes stay valid.
-- The timestamp text matches JavaScript `toISOString()`, which is what the
-- payload schema reads.
INSERT INTO "Item" ("id", "kind", "analysisId", "screenshotId", "payload", "payloadVersion", "externalId", "createdAt")
SELECT
    "id",
    'CALENDAR',
    "analysisId",
    "screenshotId",
    jsonb_build_object(
        'title', "title",
        'startAt', to_char("startAt" AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.MS"Z"'),
        'endAt', to_char("endAt" AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.MS"Z"'),
        'timeZone', "timeZone",
        'location', "optionalFields"->'location',
        'notes', "optionalFields"->'notes',
        'reminderMinutesBeforeStart', "optionalFields"->'reminderMinutesBeforeStart',
        'androidCalendarId', "androidCalendarId"
    ),
    1,
    "androidEventId",
    "createdAt"
FROM "CalendarItem";

INSERT INTO "Item" ("id", "kind", "analysisId", "screenshotId", "payload", "payloadVersion", "externalId", "createdAt")
SELECT
    "id",
    'VOCABULARY',
    "analysisId",
    "screenshotId",
    jsonb_build_object(
        'term', "term",
        'definition', "definition",
        'partOfSpeech', "partOfSpeech",
        'pronunciation', "pronunciation",
        'example', "example",
        'sourceSentence', "sourceSentence"
    ),
    1,
    NULL,
    "createdAt"
FROM "VocabularyItem";

DROP TABLE "CalendarItem";
DROP TABLE "VocabularyItem";
