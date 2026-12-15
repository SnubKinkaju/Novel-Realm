-- Works and editions. A row of novels becomes a work, and each source that publishes it holds an edition of it in
-- novel_editions, keyed by the source and the address of the novel there. Chapters and library entries name their
-- edition; chapters keep the novel_id of their work beside it, a copy the queries by work still read.
--
-- Every novel receives one edition with its own id, so that the edition of a chapter or a library entry is its
-- novel_id. A novel with a source, as the ingestion imports them, is the edition of that source at the address the
-- app's extension of the source gives the novel, as Mihon's sources name a page: the path on the site, for chikari
-- /novels/ and the slug, and its chapters, which the ingestion keeps under their number at the source, at that path
-- and their number. A novel without a source is of the reserved source 'legacy', at its own slug or its id. The
-- freshness of a novel at its source is copied to its edition. The sequence of the editions then starts above the ids
-- taken, and the seeding happens only while the table is empty: a second run leaves the editions as they are.
--
-- The API keeps serving while the migrations run, and chapters is the largest table: no statement here holds a lock
-- that stops its reads while it scans or writes every row. The columns come without a default, a check or a validated
-- key, which changes the catalogue alone. The chapters then take their edition by batches of ids, each committed on its
-- own, and NOT NULL rests on a check that is validated while reads and writes go on. The key of a chapter within its
-- edition is an index built concurrently. A batch that commits, a validation that lets writes in and a concurrent
-- build cannot run inside a transaction, so this file sets lock_timeout for its session and leaves the statements
-- outside BEGIN unless they must change together. On a replay, every step reads the catalogue first and finds its work
-- done, so none of them locks chapters.
--
-- The editions of a database that ran the first version of this migration lie at the bare slug and their chapters have
-- no address: the last step gives them the same addresses, unless a report took one already.
SET lock_timeout = '5s';

BEGIN;

CREATE TABLE IF NOT EXISTS novel_editions (
    id               BIGSERIAL PRIMARY KEY,
    novel_id         BIGINT NOT NULL REFERENCES novels(id) ON DELETE CASCADE,
    source           VARCHAR(32) NOT NULL,
    address          VARCHAR(512) NOT NULL,
    language         VARCHAR(16) NOT NULL,
    chapter_count    INT,
    latest_number    NUMERIC(10,2),
    last_chapter_at  TIMESTAMPTZ,
    last_checked_at  TIMESTAMPTZ,
    reported_by      BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_reported_at TIMESTAMPTZ,
    CONSTRAINT novel_editions_source_address_uq UNIQUE (source, address)
);

CREATE INDEX IF NOT EXISTS idx_novel_editions_novel ON novel_editions (novel_id);

DO $$
BEGIN
    IF NOT EXISTS (SELECT FROM novel_editions) AND EXISTS (SELECT FROM novels) THEN
        INSERT INTO novel_editions (id, novel_id, source, address, language, chapter_count, latest_number,
                                    last_chapter_at, last_checked_at, created_at)
        SELECT n.id, n.id, coalesce(n.source, 'legacy'),
               CASE WHEN n.source = 'chikari' THEN '/novels/' || coalesce(n.source_slug, n.slug)
                    ELSE coalesce(n.source_slug, n.slug, n.id::text) END, 'en',
               n.source_chapter_count, n.source_latest_number, n.source_last_chapter_at, n.last_synced_at,
               n.created_at AT TIME ZONE 'UTC'
          FROM novels n;

        PERFORM setval(pg_get_serial_sequence('novel_editions', 'id'), (SELECT max(id) FROM novel_editions));
    END IF;
END
$$;

COMMIT;

-- The columns and their keys to the editions, not validated yet: the catalogue alone changes, in one short transaction.
DO $$
BEGIN
    IF NOT EXISTS (SELECT FROM pg_attribute WHERE attrelid = 'chapters'::regclass AND attname = 'edition_id'
                   AND NOT attisdropped) THEN
        ALTER TABLE chapters ADD COLUMN edition_id BIGINT;
    END IF;

    IF NOT EXISTS (SELECT FROM pg_attribute WHERE attrelid = 'chapters'::regclass AND attname = 'address'
                   AND NOT attisdropped) THEN
        ALTER TABLE chapters ADD COLUMN address VARCHAR(512);
    END IF;

    IF NOT EXISTS (SELECT FROM pg_attribute WHERE attrelid = 'chapters'::regclass AND attname = 'published_at'
                   AND NOT attisdropped) THEN
        ALTER TABLE chapters ADD COLUMN published_at TIMESTAMPTZ;
    END IF;

    IF NOT EXISTS (SELECT FROM pg_attribute WHERE attrelid = 'library_entry'::regclass AND attname = 'edition_id'
                   AND NOT attisdropped) THEN
        ALTER TABLE library_entry ADD COLUMN edition_id BIGINT;
    END IF;

    IF NOT EXISTS (SELECT FROM pg_constraint WHERE conrelid = 'chapters'::regclass
                   AND conname = 'chapters_edition_id_fkey') THEN
        ALTER TABLE chapters ADD CONSTRAINT chapters_edition_id_fkey
            FOREIGN KEY (edition_id) REFERENCES novel_editions(id) ON DELETE CASCADE NOT VALID;
    END IF;

    IF NOT EXISTS (SELECT FROM pg_constraint WHERE conrelid = 'library_entry'::regclass
                   AND conname = 'library_entry_edition_id_fkey') THEN
        ALTER TABLE library_entry ADD CONSTRAINT library_entry_edition_id_fkey
            FOREIGN KEY (edition_id) REFERENCES novel_editions(id) NOT VALID;
    END IF;
END
$$;

-- Each chapter takes the edition of its novel and, for chikari, its address: the number at the source is the number
-- the ingestion stored it under, a chapter of a decimal number being one it never stored. The batches walk the ids up
-- to the last one; the chapters the running API stores meanwhile are given theirs once the check holds new ones back.
DO $$
DECLARE
    batch CONSTANT bigint := 10000;
    done bigint := 0;
    last_id bigint;
BEGIN
    IF EXISTS (SELECT FROM pg_attribute WHERE attrelid = 'chapters'::regclass AND attname = 'edition_id'
               AND attnotnull) THEN
        RETURN;
    END IF;

    SELECT coalesce(max(id), 0) INTO last_id FROM chapters;

    WHILE done < last_id LOOP
        UPDATE chapters c
           SET edition_id = c.novel_id,
               address = CASE WHEN n.source = 'chikari'
                                   AND (c.source_number IS NULL OR c.source_number = c.chapter_number)
                              THEN '/novels/' || coalesce(n.source_slug, n.slug) || '/' || c.chapter_number END
          FROM novels n
         WHERE c.id > done AND c.id <= done + batch AND c.edition_id IS NULL AND n.id = c.novel_id;

        done := done + batch;
        COMMIT;
    END LOOP;

    IF NOT EXISTS (SELECT FROM pg_constraint WHERE conrelid = 'chapters'::regclass
                   AND conname = 'chapters_edition_id_present') THEN
        ALTER TABLE chapters ADD CONSTRAINT chapters_edition_id_present CHECK (edition_id IS NOT NULL) NOT VALID;
    END IF;

    COMMIT;

    UPDATE chapters c
       SET edition_id = c.novel_id,
           address = CASE WHEN n.source = 'chikari'
                               AND (c.source_number IS NULL OR c.source_number = c.chapter_number)
                          THEN '/novels/' || coalesce(n.source_slug, n.slug) || '/' || c.chapter_number END
      FROM novels n
     WHERE c.id > last_id AND c.edition_id IS NULL AND n.id = c.novel_id;

    COMMIT;
    ALTER TABLE chapters VALIDATE CONSTRAINT chapters_edition_id_present;
    COMMIT;

    -- The check, valid now, spares SET NOT NULL its scan of the table.
    ALTER TABLE chapters ALTER COLUMN edition_id SET NOT NULL;
    ALTER TABLE chapters DROP CONSTRAINT chapters_edition_id_present;
END
$$;

-- The library entries, far fewer than the chapters, take theirs in one statement, under the same check.
DO $$
BEGIN
    IF EXISTS (SELECT FROM pg_attribute WHERE attrelid = 'library_entry'::regclass AND attname = 'edition_id'
               AND attnotnull) THEN
        RETURN;
    END IF;

    UPDATE library_entry SET edition_id = novel_id WHERE edition_id IS NULL;
    COMMIT;

    IF NOT EXISTS (SELECT FROM pg_constraint WHERE conrelid = 'library_entry'::regclass
                   AND conname = 'library_entry_edition_id_present') THEN
        ALTER TABLE library_entry ADD CONSTRAINT library_entry_edition_id_present
            CHECK (edition_id IS NOT NULL) NOT VALID;
    END IF;

    COMMIT;
    UPDATE library_entry SET edition_id = novel_id WHERE edition_id IS NULL;
    COMMIT;
    ALTER TABLE library_entry VALIDATE CONSTRAINT library_entry_edition_id_present;
    COMMIT;
    ALTER TABLE library_entry ALTER COLUMN edition_id SET NOT NULL;
    ALTER TABLE library_entry DROP CONSTRAINT library_entry_edition_id_present;
END
$$;

-- The keys to the editions, checked against the rows while reads and writes go on.
DO $$
BEGIN
    IF EXISTS (SELECT FROM pg_constraint WHERE conrelid = 'chapters'::regclass
               AND conname = 'chapters_edition_id_fkey' AND NOT convalidated) THEN
        ALTER TABLE chapters VALIDATE CONSTRAINT chapters_edition_id_fkey;
    END IF;

    COMMIT;

    IF EXISTS (SELECT FROM pg_constraint WHERE conrelid = 'library_entry'::regclass
               AND conname = 'library_entry_edition_id_fkey' AND NOT convalidated) THEN
        ALTER TABLE library_entry VALIDATE CONSTRAINT library_entry_edition_id_fkey;
    END IF;
END
$$;

-- The key of a chapter within its edition, built without stopping the writes. The key within the work,
-- chapters_novel_chapter_uq, stays until two editions of one work can hold the same numbers. A build that failed
-- leaves an index marked invalid, which goes before the build starts again.
SELECT EXISTS (SELECT FROM pg_index i JOIN pg_class c ON c.oid = i.indexrelid
               WHERE c.relname = 'chapters_edition_chapter_uq' AND NOT i.indisvalid) AS edition_key_invalid \gset
\if :edition_key_invalid
DROP INDEX CONCURRENTLY chapters_edition_chapter_uq;
\endif

CREATE UNIQUE INDEX CONCURRENTLY IF NOT EXISTS chapters_edition_chapter_uq ON chapters (edition_id, chapter_number);

DO $$
BEGIN
    IF NOT EXISTS (SELECT FROM pg_constraint WHERE conrelid = 'chapters'::regclass
                   AND conname = 'chapters_edition_chapter_uq') THEN
        ALTER TABLE chapters ADD CONSTRAINT chapters_edition_chapter_uq UNIQUE USING INDEX chapters_edition_chapter_uq;
    END IF;
END
$$;

-- A database that ran the first version: its chikari editions move to the path of their page, then the chapters of
-- those editions alone take their address, read through the key of the edition.
DO $$
DECLARE
    moved bigint[];
BEGIN
    WITH relocated AS (
        UPDATE novel_editions e
           SET address = '/novels/' || e.address
         WHERE e.source = 'chikari' AND e.address NOT LIKE '/%'
           AND NOT EXISTS (SELECT FROM novel_editions taken
                           WHERE taken.source = e.source AND taken.address = '/novels/' || e.address)
        RETURNING e.id)
    SELECT array_agg(id) INTO moved FROM relocated;

    IF moved IS NULL THEN
        RETURN;
    END IF;

    UPDATE chapters c
       SET address = e.address || '/' || c.chapter_number
      FROM novel_editions e
     WHERE e.id = ANY (moved) AND c.edition_id = e.id AND c.address IS NULL
       AND (c.source_number IS NULL OR c.source_number = c.chapter_number)
       AND NOT EXISTS (SELECT FROM chapters taken
                       WHERE taken.edition_id = c.edition_id AND taken.address = e.address || '/' || c.chapter_number);
END
$$;
