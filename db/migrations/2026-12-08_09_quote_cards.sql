-- The design of a quote card, so that every member prints the card its author made.
BEGIN;

CREATE TABLE IF NOT EXISTS quote_card (
    quote_id   bigint PRIMARY KEY REFERENCES passage_annotation (id) ON DELETE CASCADE,
    design     text NOT NULL CHECK (length(design) <= 8192),
    photo_url  varchar(512),
    updated_at timestamptz NOT NULL DEFAULT now()
);

COMMIT;
