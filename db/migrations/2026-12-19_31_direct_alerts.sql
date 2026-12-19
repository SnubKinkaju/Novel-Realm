BEGIN;
SET LOCAL lock_timeout = '10s';

-- Messages received while muted stay unread without triggering an alert on unmute.
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT FROM pg_attribute WHERE attrelid = 'dm_member'::regclass
            AND attname = 'alert_after_id' AND NOT attisdropped
    ) THEN
        ALTER TABLE dm_member ADD COLUMN alert_after_id bigint NOT NULL DEFAULT 0;
        -- An existing mute has no start time. Keep that conversation's current backlog quiet.
        UPDATE dm_member r SET alert_after_id = coalesce((
            SELECT max(m.id) FROM dm_message m
            WHERE m.conversation_id = r.conversation_id AND m.sender_id <> r.user_id
        ), 0) WHERE r.muted;
    END IF;
END
$$;

COMMIT;
