-- =====================================================================
--  The favourite GIFs of a member, kept by the server so that they follow
--  the member to a new phone or a reinstalled app. The whole GIF is kept,
--  not its id alone: the search of the provider may never return a
--  favourite again, and the picker must still show it. The URLs are those
--  of the provider only (GifUrlValidator); the service caps a member at
--  200 favourites. Idempotent, like every migration.
-- =====================================================================

BEGIN;

CREATE TABLE IF NOT EXISTS gif_favorite (
    user_id      BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    gif_id       VARCHAR(100) NOT NULL,                 -- the provider's id of the GIF
    url          VARCHAR(500) NOT NULL,                 -- the animated GIF
    preview_url  VARCHAR(500) NOT NULL,                 -- its still image
    width        INT NOT NULL CHECK (width >= 0),
    height       INT NOT NULL CHECK (height >= 0),
    title        VARCHAR(200),
    added_at     TIMESTAMPTZ NOT NULL DEFAULT clock_timestamp(),
    PRIMARY KEY (user_id, gif_id)
);

-- The picker lists a member's favourites, the most recent first.
CREATE INDEX IF NOT EXISTS idx_gif_favorite_user_added
    ON gif_favorite (user_id, added_at DESC);

COMMIT;
