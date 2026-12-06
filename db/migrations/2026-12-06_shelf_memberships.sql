-- The August 9 migration already removes links without a matching follow.
-- Hibernate currently inserts only (category_id, novel_id). Supply the owner
-- on those inserts and validate every supplied owner against the same key.
BEGIN;
SET LOCAL lock_timeout = '10s';

DO $install$
BEGIN
    IF NOT EXISTS (SELECT FROM pg_attribute WHERE attrelid = 'category_novel'::regclass
                   AND attname = 'user_id' AND NOT attisdropped) THEN
        ALTER TABLE categories ADD CONSTRAINT categories_user_id_id_uq UNIQUE (user_id, id);
        ALTER TABLE category_novel ADD COLUMN user_id bigint;
        UPDATE category_novel cn SET user_id = c.user_id FROM categories c WHERE c.id = cn.category_id;
        ALTER TABLE category_novel
            ALTER COLUMN user_id SET NOT NULL,
            ADD CONSTRAINT category_novel_owner_fk FOREIGN KEY (user_id, category_id)
                REFERENCES categories (user_id, id) ON DELETE CASCADE;
        CREATE INDEX idx_category_novel_entry ON category_novel (user_id, novel_id);

        CREATE FUNCTION fill_shelf_member_owner() RETURNS trigger
        LANGUAGE plpgsql AS $owner$
        BEGIN
            SELECT c.user_id INTO NEW.user_id FROM categories c WHERE c.id = NEW.category_id;
            RETURN NEW;
        END
        $owner$;
        CREATE TRIGGER category_novel_fill_owner BEFORE INSERT ON category_novel
            FOR EACH ROW WHEN (NEW.user_id IS NULL) EXECUTE FUNCTION fill_shelf_member_owner();
    END IF;
END
$install$;

-- No override means UNCATEGORIZED, also after the configured shelf is deleted.
CREATE TABLE IF NOT EXISTS library_shelf_preference (
    user_id bigint PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    mode varchar(8) NOT NULL,
    category_id bigint,
    CONSTRAINT library_shelf_preference_mode_ck CHECK (
        (mode = 'ASK' AND category_id IS NULL) OR (mode = 'CATEGORY' AND category_id IS NOT NULL)),
    CONSTRAINT library_shelf_preference_owner_fk FOREIGN KEY (user_id, category_id)
        REFERENCES categories (user_id, id) ON DELETE CASCADE
);

COMMIT;
