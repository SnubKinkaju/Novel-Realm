-- =====================================================================
--  Push notifications: the devices that receive them, an order of the
--  notifications that grouped ones can move in, the REACTION type, and
--  the readers of a novel. See docs/ARCHITECTURE.md (notification).
--
--  Idempotent: tools/tasks/db/migrate plays every migration each time,
--  while the API of the previous release still serves. One transaction:
--  the first ALTER of notification holds its lock until the end, so no
--  notification is written half-way through; lock_timeout makes a
--  deployment fail rather than queue the bell behind a long lock.
-- =====================================================================

BEGIN;

SET LOCAL lock_timeout = '10s';

-- The devices of a user that the server rings through FCM. A token is
-- unique: registering it from another account reassigns it, so a phone
-- shared by two accounts rings for the one signed in. The device says
-- whether it shows notifications at all and which channels are on, so
-- the server rings only a device that will show something.
CREATE TABLE IF NOT EXISTS push_device (
    id                     BIGSERIAL PRIMARY KEY,
    user_id                BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token                  VARCHAR(512) NOT NULL UNIQUE,
    notifications_enabled  BOOLEAN NOT NULL DEFAULT TRUE,
    social_enabled         BOOLEAN NOT NULL DEFAULT TRUE,   -- replies and mentions
    reactions_enabled      BOOLEAN NOT NULL DEFAULT TRUE,
    chapters_enabled       BOOLEAN NOT NULL DEFAULT TRUE,
    app_version            VARCHAR(20),
    created_at             TIMESTAMPTZ NOT NULL,
    last_seen_at           TIMESTAMPTZ NOT NULL
);


-- seq orders the notifications and is the cursor of the clients
-- (GET /api/notifications?after=<seq>). A grouped notification, such as
-- the reactions to one comment, takes a new seq each time it grows, so it
-- moves to the top and a client that already has it sees it again;
-- reading a notification leaves its seq alone. event_count is what a
-- grouped notification counts: reactions, or new chapters.
CREATE SEQUENCE IF NOT EXISTS notification_seq;

-- The columns, their backfill and the start of the sequence, once: on a
-- later run the column exists and none of this runs again.
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = current_schema() AND table_name = 'notification' AND column_name = 'seq'
    ) THEN
        ALTER TABLE notification ADD COLUMN seq BIGINT;
        ALTER TABLE notification ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ;
        ALTER TABLE notification ADD COLUMN IF NOT EXISTS event_count INT NOT NULL DEFAULT 1;

        -- The notifications already there take their seq in the order they came.
        UPDATE notification n
           SET seq = ordered.position
          FROM (SELECT id, row_number() OVER (ORDER BY created_at, id) AS position FROM notification) ordered
         WHERE n.id = ordered.id;

        UPDATE notification SET updated_at = created_at WHERE updated_at IS NULL;

        PERFORM setval('notification_seq', (SELECT COALESCE(MAX(seq), 0) FROM notification) + 1, false);

        ALTER TABLE notification ALTER COLUMN seq SET DEFAULT nextval('notification_seq');
        ALTER TABLE notification ALTER COLUMN seq SET NOT NULL;
        -- A default, so that an API that predates the column still creates notifications.
        ALTER TABLE notification ALTER COLUMN updated_at SET DEFAULT now();
        ALTER TABLE notification ALTER COLUMN updated_at SET NOT NULL;
        ALTER SEQUENCE notification_seq OWNED BY notification.seq;
    END IF;
END
$$;

-- The REACTION type, rebuilt only while the constraint lacks it: a later
-- run neither drops it nor validates the table again.
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conrelid = 'notification'::regclass
          AND conname = 'notification_type_check'
          AND pg_get_constraintdef(oid) LIKE '%REACTION%'
    ) THEN
        ALTER TABLE notification DROP CONSTRAINT IF EXISTS notification_type_check;
        ALTER TABLE notification ADD CONSTRAINT notification_type_check
            CHECK (type IN ('COMMENT_REPLY', 'MENTION', 'NEW_CHAPTER', 'REACTION'));
    END IF;
END
$$;

-- The indexes, each created once: CREATE INDEX IF NOT EXISTS locks its
-- table before it sees the index is there, which a replay must not do
-- while the API writes.
DO $$
BEGIN
    IF to_regclass('idx_push_device_user') IS NULL THEN
        CREATE INDEX idx_push_device_user ON push_device (user_id);
    END IF;

    -- The list, and the cursor: mine, by seq.
    IF to_regclass('idx_notification_user_seq') IS NULL THEN
        CREATE INDEX idx_notification_user_seq ON notification (user_id, seq DESC);
    END IF;

    IF to_regclass('idx_notification_user_created') IS NOT NULL THEN
        DROP INDEX idx_notification_user_created;
    END IF;

    -- The unread group of reactions to one comment, which a new reaction joins.
    IF to_regclass('idx_notification_open_reaction') IS NULL THEN
        CREATE INDEX idx_notification_open_reaction ON notification (user_id, comment_kind, comment_id)
            WHERE type = 'REACTION' AND NOT is_read;
    END IF;

    -- The readers of a novel, told of its new chapters.
    IF to_regclass('idx_library_entry_novel') IS NULL THEN
        CREATE INDEX idx_library_entry_novel ON library_entry (novel_id);
    END IF;
END
$$;

COMMIT;
