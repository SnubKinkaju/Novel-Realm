-- The reports of a sheet. The app of a member reads a novel on a site and reports its sheet and its chapters; the
-- server keeps one chapter per address within an edition, the first report of an address winning. It numbers the
-- chapters of an edition itself in chapter_number, in the order the site lists them, while the number the site gives,
-- decimals included, stays in source_number, which the chikari ingestion added (2026-08-25_chikari_ingestion). The
-- chapters stored before the reports have no address, so the index leaves them out.
--
-- A member may lie, so a report alone changes nothing other members rely on:
-- - chapters.unconfirmed_by names the member whose report alone vouches for a chapter, until another member lists it;
--   it is null for a chapter the ingestion stored, one the member who created the edition reported, and one two
--   members listed. Such a chapter announces nothing and moves no count of its edition, and it goes with its member.
-- - chapters.listed_late marks a chapter a report added before chapters its edition held: its number comes after
--   chapters it precedes on the site, so having read it never opens what is said of them.
-- - novel_editions.pending_sheet_change and pending_sheet_by keep a change of the fields of a sheet that one member
--   reported, until a second member reports the same one.
-- - novel_editions.reported_check_at and reported_check_by keep the last member who checked the edition at its site;
--   last_checked_at, which other members trust, moves only when two members checked it within the hour.
--
-- The chapters keep serving reads and writes: the index is built concurrently, the columns change the catalogue alone,
-- and the key of unconfirmed_by is validated while writes go on. This file sets lock_timeout for its session, since
-- the concurrent statements run outside a transaction.
SET lock_timeout = '5s';

SELECT EXISTS (SELECT FROM pg_index i JOIN pg_class c ON c.oid = i.indexrelid
               WHERE c.relname = 'chapters_edition_address_uq' AND NOT i.indisvalid) AS address_key_invalid \gset
\if :address_key_invalid
DROP INDEX CONCURRENTLY chapters_edition_address_uq;
\endif

CREATE UNIQUE INDEX CONCURRENTLY IF NOT EXISTS chapters_edition_address_uq
    ON chapters (edition_id, address) WHERE address IS NOT NULL;

DO $$
BEGIN
    IF NOT EXISTS (SELECT FROM pg_attribute WHERE attrelid = 'chapters'::regclass AND attname = 'unconfirmed_by'
                   AND NOT attisdropped) THEN
        ALTER TABLE chapters ADD COLUMN unconfirmed_by BIGINT;
    END IF;

    -- A constant default is kept in the catalogue: the rows are not rewritten.
    IF NOT EXISTS (SELECT FROM pg_attribute WHERE attrelid = 'chapters'::regclass AND attname = 'listed_late'
                   AND NOT attisdropped) THEN
        ALTER TABLE chapters ADD COLUMN listed_late BOOLEAN NOT NULL DEFAULT FALSE;
    END IF;

    IF NOT EXISTS (SELECT FROM pg_constraint WHERE conrelid = 'chapters'::regclass
                   AND conname = 'chapters_unconfirmed_by_fkey') THEN
        ALTER TABLE chapters ADD CONSTRAINT chapters_unconfirmed_by_fkey
            FOREIGN KEY (unconfirmed_by) REFERENCES users(id) ON DELETE CASCADE NOT VALID;
    END IF;
END
$$;

DO $$
BEGIN
    IF EXISTS (SELECT FROM pg_constraint WHERE conrelid = 'chapters'::regclass
               AND conname = 'chapters_unconfirmed_by_fkey' AND NOT convalidated) THEN
        ALTER TABLE chapters VALIDATE CONSTRAINT chapters_unconfirmed_by_fkey;
    END IF;
END
$$;

-- The chapters a member alone vouches for, which the deletion of the member removes, and which an administrator lists.
SELECT EXISTS (SELECT FROM pg_index i JOIN pg_class c ON c.oid = i.indexrelid
               WHERE c.relname = 'idx_chapters_unconfirmed' AND NOT i.indisvalid) AS unconfirmed_index_invalid \gset
\if :unconfirmed_index_invalid
DROP INDEX CONCURRENTLY idx_chapters_unconfirmed;
\endif

CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_chapters_unconfirmed
    ON chapters (unconfirmed_by) WHERE unconfirmed_by IS NOT NULL;

BEGIN;

ALTER TABLE novel_editions
    ADD COLUMN IF NOT EXISTS pending_sheet_change VARCHAR(64),
    ADD COLUMN IF NOT EXISTS pending_sheet_by BIGINT REFERENCES users(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS reported_check_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS reported_check_by BIGINT REFERENCES users(id) ON DELETE SET NULL;

COMMIT;
