-- The catalogue the Playwright specs read on a fresh database: one novel and its first two chapters. The development
-- stack fills its catalogue through ingestion, which a throwaway stack in CI does not run, so the E2E Web workflow
-- applies this file once the API is up. Running it again changes nothing: the slug and the chapter numbers are keys.

INSERT INTO novels (slug, title, author, description, status, created_at, updated_at)
VALUES (
    'e2e-fixture-novel',
    'Les Archives de Brume',
    'Auteur de Test',
    'Un roman de test, inséré par les tests de bout en bout du site.',
    'ONGOING',
    now(),
    now()
)
ON CONFLICT (slug) DO NOTHING;

INSERT INTO chapters (novel_id, chapter_number, title, content, created_at, updated_at)
SELECT novel.id, chapter.number, chapter.title, chapter.content, now(), now()
FROM novels AS novel
CROSS JOIN (
    VALUES
        (1, 'Le Premier Registre', E'La brume couvrait encore la ville quand Elise ouvrit le premier registre.\n\nChaque page portait le nom d''un voyageur disparu.'),
        (2, 'Le Second Registre', E'Le second registre était plus ancien, et ses pages sentaient la pluie.\n\nElise le referma sans un bruit.')
) AS chapter (number, title, content)
WHERE novel.slug = 'e2e-fixture-novel'
ON CONFLICT ON CONSTRAINT chapters_novel_chapter_uq DO NOTHING;
