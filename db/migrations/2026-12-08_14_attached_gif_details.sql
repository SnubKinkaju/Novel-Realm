-- =====================================================================
--  The GIF attached to a comment or a direct message keeps what the
--  picker knew of it: the provider's id and its size, and for a message
--  its still image too. Another reader can then add it to their own
--  favourite GIFs under the same id the picker uses. Rows written before
--  keep NULL: the API derives a key from their URL. Idempotent, like
--  every migration.
-- =====================================================================

BEGIN;

ALTER TABLE chapter_comment
    ADD COLUMN IF NOT EXISTS gif_id     VARCHAR(100),
    ADD COLUMN IF NOT EXISTS gif_width  INT CHECK (gif_width >= 0),
    ADD COLUMN IF NOT EXISTS gif_height INT CHECK (gif_height >= 0);

ALTER TABLE passage_annotation
    ADD COLUMN IF NOT EXISTS gif_id     VARCHAR(100),
    ADD COLUMN IF NOT EXISTS gif_width  INT CHECK (gif_width >= 0),
    ADD COLUMN IF NOT EXISTS gif_height INT CHECK (gif_height >= 0);

ALTER TABLE dm_message
    ADD COLUMN IF NOT EXISTS gif_preview_url varchar(2048),
    ADD COLUMN IF NOT EXISTS gif_id          varchar(100),
    ADD COLUMN IF NOT EXISTS gif_width       integer CHECK (gif_width >= 0),
    ADD COLUMN IF NOT EXISTS gif_height      integer CHECK (gif_height >= 0);

COMMIT;
