-- A readable fingerprint of the schema, for `mise db:check-schema`: one sorted line per object, so two identical
-- schemas give identical outputs and `diff` shows what differs.
--
-- Column defaults are left out on purpose: those of BIGSERIAL columns name their sequence, which can differ between
-- two databases of the same schema.
SELECT 'colonne  ' || table_name || '.' || column_name
       || ' ' || data_type
       || COALESCE('(' || character_maximum_length || ')', '')
       || CASE WHEN is_nullable = 'YES' THEN ' NULL' ELSE ' NOT NULL' END
  FROM information_schema.columns
 WHERE table_schema = 'public'

UNION ALL

SELECT 'index    ' || tablename || '.' || indexname
  FROM pg_indexes
 WHERE schemaname = 'public'

UNION ALL

-- contype is "char", not text: without the cast, PostgreSQL cannot choose an || operator and rejects the query.
SELECT 'contrainte ' || rel.relname || '.' || con.conname || ' ' || con.contype::text
  FROM pg_constraint con
  JOIN pg_class rel ON rel.oid = con.conrelid
  JOIN pg_namespace nsp ON nsp.oid = rel.relnamespace
 WHERE nsp.nspname = 'public'

 ORDER BY 1;
