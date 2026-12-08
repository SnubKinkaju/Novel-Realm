-- The profile's customisation: which tabs members see, a profile colour and a pinned quote. Everything stays private
-- by default, as the shared library does.
BEGIN;

ALTER TABLE social_preference ADD COLUMN IF NOT EXISTS show_comments boolean NOT NULL DEFAULT false;
ALTER TABLE social_preference ADD COLUMN IF NOT EXISTS show_stats boolean NOT NULL DEFAULT false;
ALTER TABLE social_preference ADD COLUMN IF NOT EXISTS accent varchar(16)
    CHECK (accent IN ('crimson', 'ember', 'amber', 'emerald', 'azure', 'violet'));
ALTER TABLE social_preference ADD COLUMN IF NOT EXISTS pinned_post_id bigint REFERENCES social_post ON DELETE SET NULL;

COMMIT;
