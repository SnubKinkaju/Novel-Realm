-- The merge of two works by an administrator. The editions of the absorbed work move to the kept work with their
-- chapters, the data of its members follow, and its row goes. work_merge logs each merge and keeps the absorbed id,
-- which the reads of a novel follow to the work that holds its editions now; kept_novel_id has no foreign key, since
-- the kept work may be absorbed in its turn. merged_at marks an edition a merge brought in, so that the work's own
-- edition stays the one its new readers follow.
--
-- A merged work holds editions of several sources, whose chapter numbers overlap: a chapter is keyed by its number
-- within its edition alone, the reads of a work's chapters by number keep an index of their own, built concurrently
-- since chapters keeps serving, and the spoiler gate compares numbers within one edition only. This file sets
-- lock_timeout for its session, since the concurrent build runs outside a transaction.
SET lock_timeout = '5s';

BEGIN;

CREATE TABLE IF NOT EXISTS work_merge (
    id                BIGSERIAL PRIMARY KEY,
    kept_novel_id     BIGINT NOT NULL,
    absorbed_novel_id BIGINT NOT NULL,
    absorbed_title    VARCHAR(255) NOT NULL,
    merged_by         BIGINT REFERENCES users(id) ON DELETE SET NULL,
    merged_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT work_merge_absorbed_uq UNIQUE (absorbed_novel_id),
    CONSTRAINT work_merge_two_works_check CHECK (kept_novel_id <> absorbed_novel_id)
);

ALTER TABLE novel_editions ADD COLUMN IF NOT EXISTS merged_at TIMESTAMPTZ;

COMMIT;

SELECT EXISTS (SELECT FROM pg_index i JOIN pg_class c ON c.oid = i.indexrelid
               WHERE c.relname = 'idx_chapters_novel_number' AND NOT i.indisvalid) AS novel_number_invalid \gset
\if :novel_number_invalid
DROP INDEX CONCURRENTLY idx_chapters_novel_number;
\endif

CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_chapters_novel_number ON chapters (novel_id, chapter_number);

BEGIN;

DO $$
BEGIN
    IF EXISTS (SELECT FROM pg_constraint WHERE conrelid = 'chapters'::regclass
               AND conname = 'chapters_novel_chapter_uq') THEN
        ALTER TABLE chapters DROP CONSTRAINT chapters_novel_chapter_uq;
    END IF;
END
$$;

-- The one gate of what a member wrote about a chapter: posts, quotes, profile comments, shares and excerpts. It opens to
-- the author and to whoever read that chapter or a later one of its edition. A later chapter is one the edition holds
-- after it in the order of the site, which the server's numbers follow, and whose number at the site, when both have
-- one, is not lower: a chapter a report added late, before chapters already there, opens nothing but itself.
-- Otherwise an item its author marked as a spoiler stays closed, and an unmarked one follows the viewer's mode: open on
-- a novel they have not started in any edition (READING), never open (ALWAYS), always open (NEVER). An item about no
-- chapter is always open.
CREATE OR REPLACE FUNCTION spoiler_open(viewer bigint, author bigint, chapter bigint, marked boolean) RETURNS boolean
LANGUAGE sql STABLE AS $$
    SELECT chapter IS NULL OR viewer = author
        OR EXISTS (SELECT 1 FROM chapters place JOIN chapters later ON later.edition_id = place.edition_id
            AND later.chapter_number >= place.chapter_number
            AND (later.id = place.id OR (NOT later.listed_late AND (later.source_number IS NULL
                OR place.source_number IS NULL OR later.source_number >= place.source_number)))
            JOIN chapter_progress progress ON progress.chapter_id = later.id AND progress.user_id = viewer
            WHERE place.id = chapter AND progress.is_read)
        OR (NOT marked AND CASE coalesce((SELECT spoiler_mode FROM social_preference WHERE user_id = viewer), 'READING')
            WHEN 'NEVER' THEN true
            WHEN 'READING' THEN NOT EXISTS (SELECT 1 FROM chapters place JOIN chapters started ON started.novel_id = place.novel_id
                JOIN chapter_progress progress ON progress.chapter_id = started.id AND progress.user_id = viewer
                WHERE place.id = chapter AND progress.is_read)
            ELSE false END)
$$;

COMMIT;
