-- The automatic update of the library, a choice of each member, off as in Mihon until the member turns it on. Only a
-- member who turned it on is told of the new chapters of the novels they read; the app mirrors the choice to check the
-- sources of the library in the background. A constant default fills the existing rows without rewriting the table.
--
-- The readers of an edition, whom the chapters a member reports of it concern, and the editions of a library, which the
-- news of the library answer, are found through the edition of each library entry.
BEGIN;

SET LOCAL lock_timeout = '10s';

ALTER TABLE users ADD COLUMN IF NOT EXISTS auto_library_update BOOLEAN NOT NULL DEFAULT FALSE;

CREATE INDEX IF NOT EXISTS idx_library_entry_edition ON library_entry (edition_id);

COMMIT;
