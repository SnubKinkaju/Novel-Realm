-- A profile without a chosen colour now takes the colours of its banner; "none" keeps the app's own colours.
BEGIN;

ALTER TABLE social_preference DROP CONSTRAINT IF EXISTS social_preference_accent_check;
ALTER TABLE social_preference ADD CONSTRAINT social_preference_accent_check
    CHECK (accent IN ('none', 'crimson', 'ember', 'amber', 'emerald', 'azure', 'violet'));

COMMIT;
