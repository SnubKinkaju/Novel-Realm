-- Old category inserts omit position. The sequence appends above every assigned rank,
-- including after a reorder, which only permutes existing positions.
BEGIN;
SET LOCAL lock_timeout = '10s';

DO $$
BEGIN
    IF NOT EXISTS (SELECT FROM pg_attribute WHERE attrelid = 'categories'::regclass
                   AND attname = 'position' AND NOT attisdropped) THEN
        ALTER TABLE categories ADD COLUMN position bigint;
        WITH ranked AS (
            SELECT id, row_number() OVER (PARTITION BY user_id ORDER BY name, id) - 1 AS position
            FROM categories
        )
        UPDATE categories c SET position = r.position FROM ranked r WHERE r.id = c.id;

        CREATE SEQUENCE category_position_seq OWNED BY categories.position;
        PERFORM setval('category_position_seq', greatest(coalesce(max(position), 0) + 1, 1), false)
        FROM categories;
        ALTER TABLE categories
            ALTER COLUMN position SET DEFAULT nextval('category_position_seq'),
            ALTER COLUMN position SET NOT NULL,
            ADD CONSTRAINT categories_position_nonnegative CHECK (position >= 0),
            ADD CONSTRAINT categories_user_position_uq UNIQUE (user_id, position) DEFERRABLE INITIALLY IMMEDIATE;
    END IF;
END
$$;
COMMIT;
