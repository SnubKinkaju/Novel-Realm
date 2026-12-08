-- =====================================================================
--  Undoing a block, and reporting a reply of the Fil.
--
--  social_restriction gets the date of each block or mute, so that the
--  list of the members a reader blocked, where « Débloquer » lives, shows
--  the latest block first. The rows already stored take the date of this
--  migration: their real date was never kept.
--
--  social_report gets a third kind, REPLY: a report of one reply under a
--  post. It keeps the reply in reply_id and its post in post_id, so the
--  moderator finds both. A reply removed afterwards leaves its report with
--  reply_id NULL, as a removed post already does with post_id. A reader
--  reports a reply once.
--
--  Idempotent, like every migration: the columns and the indexes are added
--  only when missing, and the two rewritten checks are dropped and added
--  again under their names.
-- =====================================================================

BEGIN;

ALTER TABLE social_restriction
    ADD COLUMN IF NOT EXISTS created_at timestamptz NOT NULL DEFAULT clock_timestamp();

ALTER TABLE social_report
    ADD COLUMN IF NOT EXISTS reply_id bigint REFERENCES social_reply ON DELETE SET NULL;

-- Both checks were declared inline (2026-12-08_02_member_social.sql), so PostgreSQL named them social_report_kind_check
-- and social_report_check; the shape check now has a name of its own.
ALTER TABLE social_report DROP CONSTRAINT IF EXISTS social_report_check;
ALTER TABLE social_report DROP CONSTRAINT IF EXISTS social_report_kind_check;
ALTER TABLE social_report ADD CONSTRAINT social_report_kind_check CHECK (kind IN ('MEMBER', 'POST', 'REPLY'));

ALTER TABLE social_report DROP CONSTRAINT IF EXISTS social_report_shape_check;
ALTER TABLE social_report ADD CONSTRAINT social_report_shape_check CHECK (reporter_id <> member_id
    AND (kind IN ('POST', 'REPLY') OR post_id IS NULL)
    AND (kind = 'REPLY' OR reply_id IS NULL));

CREATE UNIQUE INDEX IF NOT EXISTS social_report_reply
    ON social_report (reporter_id, reply_id) WHERE kind = 'REPLY';

COMMIT;
