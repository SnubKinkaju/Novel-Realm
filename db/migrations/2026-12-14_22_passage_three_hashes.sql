-- A passage anchor keeps three hashes, frozen when it is written: its paragraph (text_hash, already there), the
-- paragraph before it (prev_hash) and the paragraph after it (next_hash). The neighbours tell two identical paragraphs
-- apart and find a paragraph whose own text changed. The first paragraph of a chapter has no prev_hash and the last no
-- next_hash, so both stay nullable. A comment also keeps the first 150 characters of its paragraph (excerpt), shown
-- when the paragraph is gone; a reaction has none.
--
-- The rows written before this migration are filled by the API at its start (PassageAnchorBackfillJob, property
-- novelrealm.passage.backfill-anchors), since SQL cannot split a chapter into paragraphs exactly as Java does.
--
-- A quote keeps at most 500 characters of text, which the app now sends: the limit holds here too. The API measured it
-- in UTF-16 units, never fewer than the characters length() counts, so the rows already stored pass the check.
BEGIN;

SET LOCAL lock_timeout = '10s';

ALTER TABLE passage_annotation
    ADD COLUMN IF NOT EXISTS prev_hash varchar(32),
    ADD COLUMN IF NOT EXISTS next_hash varchar(32),
    ADD COLUMN IF NOT EXISTS excerpt varchar(150);

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'passage_annotation_quoted_text_length_check') THEN
        ALTER TABLE passage_annotation ADD CONSTRAINT passage_annotation_quoted_text_length_check
            CHECK (length(quoted_text) <= 500);
    END IF;
END $$;

COMMIT;
