-- Only one request may run the AI for a kind switch of one draft.

-- "switchLockedUntil": set while that request runs. The lock ends by itself at
-- this time, so a server that stops during the AI call cannot block the draft.
ALTER TABLE "Analysis" ADD COLUMN "switchLockedUntil" TIMESTAMPTZ(3);
