-- A quote may cover several paragraphs: it runs from (block_index, start_offset) to
-- (end_block_index, end_offset), and quote_range_hash, the fingerprint of the quoted text,
-- finds the anchor again after a re-ingestion. Existing quotes, comments and reactions keep
-- both columns NULL.
BEGIN;

ALTER TABLE passage_annotation
    ADD COLUMN IF NOT EXISTS end_block_index integer,
    ADD COLUMN IF NOT EXISTS quote_range_hash varchar(32);

ALTER TABLE passage_annotation DROP CONSTRAINT IF EXISTS passage_annotation_quote_range_check;
ALTER TABLE passage_annotation ADD CONSTRAINT passage_annotation_quote_range_check CHECK (
    (end_block_index IS NULL AND quote_range_hash IS NULL)
    OR (kind = 'QUOTE' AND end_block_index IS NOT NULL AND end_block_index > block_index
        AND quote_range_hash IS NOT NULL)
);

COMMIT;
