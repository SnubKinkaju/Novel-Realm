-- One account per address, whatever case it was typed in (#115). The unique key of users.email compares the exact
-- case, so a case variant of a member's address, an administrator's included, could open a second account. The API now
-- stores new addresses in lowercase and looks every address up with lower(email); this index makes that lookup use an
-- index and refuses a second account whatever its case. Stored addresses keep their case: the tokens already issued
-- carry it as their subject.
--
-- Two accounts whose addresses differ only by case would make the index fail: they are refused first, by their ids,
-- for the owner to merge or delete by hand, since which one keeps the address is a choice of the owner. A second run
-- finds the index and changes nothing.
BEGIN;
SET LOCAL lock_timeout = '10s';

DO $$
DECLARE
    duplicates text;
BEGIN
    SELECT string_agg(address || ' (ids ' || ids || ')', '; ' ORDER BY address)
      INTO duplicates
      FROM (SELECT lower(email) AS address, string_agg(id::text, ', ' ORDER BY id) AS ids
              FROM users
             GROUP BY lower(email)
            HAVING count(*) > 1) shared;

    IF duplicates IS NOT NULL THEN
        RAISE EXCEPTION 'Accounts share an email once lowercased, merge or delete them first: %', duplicates;
    END IF;
END
$$;

CREATE UNIQUE INDEX IF NOT EXISTS users_email_lower_key ON users (lower(email));

COMMIT;
