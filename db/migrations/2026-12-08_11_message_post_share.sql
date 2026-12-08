-- A message can share a post of the Fil. It keeps only the post's id: every member who reads the message reads the
-- post live, with their own rights to it, so a post deleted, taken down or out of their reach shows as unavailable.
BEGIN;

ALTER TABLE dm_message ADD COLUMN IF NOT EXISTS post_id bigint;

-- The checks of the kind and of the content, named so that this migration and db/init/01_init.sql name them alike.
ALTER TABLE dm_message DROP CONSTRAINT IF EXISTS dm_message_kind_check;
ALTER TABLE dm_message DROP CONSTRAINT IF EXISTS dm_message_check;
ALTER TABLE dm_message DROP CONSTRAINT IF EXISTS dm_message_content_check;

ALTER TABLE dm_message ADD CONSTRAINT dm_message_kind_check
    CHECK (kind IN ('TEXT', 'GIF', 'NOVEL', 'CHAPTER', 'QUOTE', 'POST'));
ALTER TABLE dm_message ADD CONSTRAINT dm_message_content_check CHECK (removed_at IS NOT NULL OR CASE kind
    WHEN 'TEXT' THEN body IS NOT NULL AND length(body) BETWEEN 1 AND 2000
    WHEN 'GIF' THEN gif_url IS NOT NULL
    WHEN 'NOVEL' THEN novel_id IS NOT NULL
    WHEN 'CHAPTER' THEN novel_id IS NOT NULL AND chapter_id IS NOT NULL
    WHEN 'QUOTE' THEN novel_id IS NOT NULL AND chapter_id IS NOT NULL AND quote_id IS NOT NULL AND quote_text IS NOT NULL
    WHEN 'POST' THEN post_id IS NOT NULL END);

COMMIT;
