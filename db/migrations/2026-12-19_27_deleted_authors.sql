-- A deleted account keeps only its author identity. Existing accounts start active.
BEGIN;
SET LOCAL lock_timeout = '10s';

ALTER TABLE users ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMPTZ;
ALTER TABLE users ALTER COLUMN email DROP NOT NULL, ALTER COLUMN provider DROP NOT NULL;
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid = 'users'::regclass AND conname = 'users_account_check') THEN
        ALTER TABLE users ADD CONSTRAINT users_account_check CHECK (
        (deleted_at IS NULL AND email IS NOT NULL AND provider IS NOT NULL)
        OR (deleted_at IS NOT NULL AND email IS NULL AND provider IS NULL AND password IS NULL
            AND pseudo = 'Deleted account' AND bio IS NULL AND avatar_url IS NULL AND banner_url IS NULL AND language IS NULL)
    );
    END IF;
END
$$;

-- Approved readers retain access to a private author's posts after both sides of the follow have gone.
CREATE TABLE IF NOT EXISTS social_retained_reader (
    author_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    viewer_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    PRIMARY KEY (author_id, viewer_id),
    CHECK (author_id <> viewer_id)
);
CREATE INDEX IF NOT EXISTS social_retained_viewer ON social_retained_reader (viewer_id);

CREATE OR REPLACE FUNCTION social_can_read(viewer bigint, member bigint) RETURNS boolean
LANGUAGE sql STABLE AS $$
    SELECT viewer = member OR (NOT social_hidden(viewer, member) AND (
        NOT EXISTS (SELECT 1 FROM social_preference WHERE user_id = member AND private_profile)
        OR EXISTS (SELECT 1 FROM social_follow WHERE follower_id = viewer AND followed_id = member AND status = 'FOLLOWING')
        OR EXISTS (SELECT 1 FROM social_retained_reader WHERE author_id = member AND viewer_id = viewer)
    ))
$$;

COMMIT;
