-- A post its author declares a spoiler is veiled for every other member until they reveal it, whatever they read.
BEGIN;

ALTER TABLE social_post ADD COLUMN IF NOT EXISTS is_spoiler BOOLEAN NOT NULL DEFAULT FALSE;

COMMIT;
