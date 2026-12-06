BEGIN;
SET LOCAL lock_timeout = '10s';

ALTER TABLE chapter_progress
    ADD COLUMN IF NOT EXISTS last_opened_at timestamptz,
    ADD COLUMN IF NOT EXISTS last_finished_at timestamptz;

CREATE INDEX IF NOT EXISTS idx_chapter_progress_opened
    ON chapter_progress (user_id, last_opened_at DESC, chapter_id DESC)
    WHERE last_opened_at IS NOT NULL;

COMMIT;
