-- The ingestion once stored « Chapitre N » for a chapter the source left untitled; it now stores a blank title, which
-- each client names by its number in its own language. Only that exact generated text matches: a real title such as
-- « Chapitre 1 — La marée » keeps its words, and a second run finds nothing left to change.
BEGIN;
SET LOCAL lock_timeout = '10s';

UPDATE chapters
SET title = ''
WHERE title = 'Chapitre ' || chapter_number;

COMMIT;
