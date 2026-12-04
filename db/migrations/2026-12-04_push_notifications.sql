-- =====================================================================
--  Push notifications: the devices that receive them, an order of the
--  notifications that grouped ones can move in, the REACTION type, and
--  the readers of a novel. See docs/ARCHITECTURE.md (notification).
--
--  Idempotent: tools/tasks/db/migrate plays every migration each time.
-- =====================================================================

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

CREATE INDEX IF NOT EXISTS idx_push_device_user
    ON push_device (user_id);

-- seq orders the notifications and is the cursor of the clients
-- (GET /api/notifications?after=<seq>). A grouped notification, such as
-- the reactions to one comment, takes a new seq each time it grows, so it
-- moves to the top and a client that already has it sees it again;
-- reading a notification leaves its seq alone. event_count is what a
-- grouped notification counts: reactions, or new chapters.
CREATE SEQUENCE IF NOT EXISTS notification_seq;

ALTER TABLE notification ADD COLUMN IF NOT EXISTS seq         BIGINT;
ALTER TABLE notification ADD COLUMN IF NOT EXISTS updated_at  TIMESTAMPTZ;
ALTER TABLE notification ADD COLUMN IF NOT EXISTS event_count INT NOT NULL DEFAULT 1;

-- The notifications already there take their seq in the order they came.
UPDATE notification n
   SET seq = ordered.position
  FROM (SELECT id, row_number() OVER (ORDER BY created_at, id) AS position FROM notification) ordered
 WHERE n.id = ordered.id
   AND n.seq IS NULL;

UPDATE notification SET updated_at = created_at WHERE updated_at IS NULL;

-- The sequence goes on after the highest seq, and never goes back.
SELECT setval(
    'notification_seq',
    GREATEST(
        (SELECT COALESCE(MAX(seq), 0) FROM notification),
        (SELECT CASE WHEN is_called THEN last_value ELSE last_value - 1 END FROM notification_seq)
    ) + 1,
    false
);

ALTER TABLE notification ALTER COLUMN seq SET DEFAULT nextval('notification_seq');
ALTER TABLE notification ALTER COLUMN seq SET NOT NULL;
-- A default, so that an API that predates the column still creates notifications.
ALTER TABLE notification ALTER COLUMN updated_at SET DEFAULT now();
ALTER TABLE notification ALTER COLUMN updated_at SET NOT NULL;
ALTER SEQUENCE notification_seq OWNED BY notification.seq;

ALTER TABLE notification DROP CONSTRAINT IF EXISTS notification_type_check;
ALTER TABLE notification ADD CONSTRAINT notification_type_check
    CHECK (type IN ('COMMENT_REPLY', 'MENTION', 'NEW_CHAPTER', 'REACTION'));

-- The list, and the cursor: mine, by seq.
DROP INDEX IF EXISTS idx_notification_user_created;
CREATE INDEX IF NOT EXISTS idx_notification_user_seq
    ON notification (user_id, seq DESC);

-- The unread group of reactions to one comment, which a new reaction joins.
CREATE INDEX IF NOT EXISTS idx_notification_open_reaction
    ON notification (user_id, comment_kind, comment_id)
    WHERE type = 'REACTION' AND NOT is_read;

-- The readers of a novel, told of its new chapters.
CREATE INDEX IF NOT EXISTS idx_library_entry_novel
    ON library_entry (novel_id);
