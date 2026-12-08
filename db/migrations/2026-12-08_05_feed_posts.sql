-- The posts of the Fil: a free note beside quotes and reviews, the author's words on every kind, up to four images,
-- an admin takedown, the reasons of a report, the posts a member hid and the acceptance of the community rules.
BEGIN;

-- The kinds and the shape of a post, named so that this migration and db/init/01_init.sql name them alike.
DO $$
DECLARE
    name text;
BEGIN
    FOR name IN SELECT conname FROM pg_constraint WHERE conrelid = 'social_post'::regclass AND contype = 'c'
        AND conname NOT IN ('social_post_kind_check', 'social_post_shape_check', 'social_post_book_check',
            'social_post_rating_check')
    LOOP
        EXECUTE format('ALTER TABLE social_post DROP CONSTRAINT %I', name);
    END LOOP;
END $$;

ALTER TABLE social_post DROP CONSTRAINT IF EXISTS social_post_kind_check;
UPDATE social_post SET kind = 'NOTE' WHERE kind = 'READING_RECAP';

-- The body is the author's words: the quoted text is read from the quote and the review from the review.
UPDATE social_post SET body = NULL WHERE kind IN ('QUOTE', 'REVIEW');

-- One post per quote and per review: the newest stays, as the quotes already read it.
DELETE FROM social_post p WHERE p.quote_id IS NOT NULL
    AND EXISTS (SELECT 1 FROM social_post o WHERE o.quote_id = p.quote_id AND o.id > p.id);
DELETE FROM social_post p WHERE p.review_id IS NOT NULL
    AND EXISTS (SELECT 1 FROM social_post o WHERE o.review_id = p.review_id AND o.id > p.id);

ALTER TABLE social_post ALTER COLUMN novel_id DROP NOT NULL;
ALTER TABLE social_post ADD COLUMN IF NOT EXISTS hidden_at timestamptz;

ALTER TABLE social_post ADD CONSTRAINT social_post_kind_check CHECK (kind IN ('NOTE', 'QUOTE', 'REVIEW'));

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'social_post_shape_check') THEN
        ALTER TABLE social_post ADD CONSTRAINT social_post_shape_check CHECK (
            (kind = 'NOTE' AND quote_id IS NULL AND review_id IS NULL)
            OR (kind = 'QUOTE' AND quote_id IS NOT NULL AND chapter_id IS NOT NULL AND review_id IS NULL)
            OR (kind = 'REVIEW' AND review_id IS NOT NULL AND quote_id IS NULL));
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'social_post_book_check') THEN
        ALTER TABLE social_post ADD CONSTRAINT social_post_book_check CHECK (
            (kind = 'NOTE' OR novel_id IS NOT NULL) AND (chapter_id IS NULL OR novel_id IS NOT NULL));
    END IF;
END $$;

CREATE UNIQUE INDEX IF NOT EXISTS social_post_quote_once ON social_post (quote_id) WHERE quote_id IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS social_post_review_once ON social_post (review_id) WHERE review_id IS NOT NULL;

-- An uploaded image waits without a post until one binds it; a post that goes leaves its images to the orphan job.
CREATE TABLE IF NOT EXISTS social_media (
    id bigserial PRIMARY KEY,
    owner_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    post_id bigint REFERENCES social_post ON DELETE SET NULL,
    position smallint CHECK (position BETWEEN 0 AND 3),
    url varchar(512) NOT NULL,
    width int NOT NULL CHECK (width > 0),
    height int NOT NULL CHECK (height > 0),
    colour int NOT NULL,
    alt varchar(500),
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    UNIQUE (post_id, position)
);
CREATE INDEX IF NOT EXISTS social_media_owner ON social_media (owner_id, created_at DESC);
CREATE INDEX IF NOT EXISTS social_media_orphan ON social_media (created_at) WHERE post_id IS NULL;

-- « Masquer »: the posts a member no longer wants to see.
CREATE TABLE IF NOT EXISTS social_hidden_post (
    owner_id bigint NOT NULL REFERENCES users ON DELETE CASCADE,
    post_id bigint NOT NULL REFERENCES social_post ON DELETE CASCADE,
    PRIMARY KEY (owner_id, post_id)
);

ALTER TABLE social_report ADD COLUMN IF NOT EXISTS reason_code varchar(16)
    CHECK (reason_code IN ('SPOILER', 'HARASSMENT', 'INAPPROPRIATE', 'SPAM', 'OTHER'));
ALTER TABLE social_report ALTER COLUMN reason DROP NOT NULL;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'social_report_reason_check') THEN
        ALTER TABLE social_report ADD CONSTRAINT social_report_reason_check
            CHECK (reason_code IS NOT NULL OR reason IS NOT NULL);
    END IF;
END $$;

ALTER TABLE social_preference ADD COLUMN IF NOT EXISTS terms_accepted_at timestamptz;

COMMIT;
