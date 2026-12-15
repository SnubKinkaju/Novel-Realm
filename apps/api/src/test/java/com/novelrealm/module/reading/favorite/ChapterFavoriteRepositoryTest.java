package com.novelrealm.module.reading.favorite;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.Query;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.novelrealm.PostgresContainerConfiguration;

@DataJpaTest
@Import(PostgresContainerConfiguration.class)
class ChapterFavoriteRepositoryTest {

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private ChapterFavoriteRepository favorites;

    @Test
    void listsTheFavoritesOfTheReaderInOneNovelWithTheLatestFirst() {
        long reader = insert(entities.getEntityManager().createNativeQuery("""
                INSERT INTO users (pseudo, email, provider, created_at, updated_at)
                VALUES ('reader', 'reader@example.com', 'LOCAL', now(), now()) RETURNING id
                """));
        long novel = novel("kept");
        long otherNovel = novel("other");
        long older = chapter(novel, 1);
        long newer = chapter(novel, 2);
        favorite(reader, older, "2026-01-01 10:00:00");
        favorite(reader, newer, "2026-01-02 10:00:00");
        favorite(reader, chapter(otherNovel, 1), "2026-01-03 10:00:00");

        assertThat(favorites.findInNovelNewestFirst(reader, novel))
                .extracting(ChapterFavoriteEntity::getChapterId)
                .containsExactly(newer, older);
        assertThat(favorites.countByUserId(reader)).isEqualTo(3);
    }

    private long novel(String slug) {
        return insert(entities.getEntityManager()
                .createNativeQuery("""
                        WITH novel AS (
                            INSERT INTO novels (slug, title, author, description, status, created_at, updated_at)
                            VALUES (:slug, 'Title', 'Author', 'Description', 'ONGOING', now(), now()) RETURNING id)
                        INSERT INTO novel_editions (novel_id, source, address, language)
                        SELECT id, 'legacy', 'novel-' || id, 'en' FROM novel RETURNING novel_id
                        """)
                .setParameter("slug", slug));
    }

    private long chapter(long novelId, int number) {
        return insert(entities.getEntityManager()
                .createNativeQuery("""
                        INSERT INTO chapters (novel_id, edition_id, chapter_number, title, content, created_at, updated_at)
                        SELECT novel_id, id, :number, 'Chapter', 'Text', now(), now()
                        FROM novel_editions WHERE novel_id = :novelId RETURNING id
                        """)
                .setParameter("novelId", novelId)
                .setParameter("number", number));
    }

    private void favorite(long userId, long chapterId, String favoritedAt) {
        entities.getEntityManager()
                .createNativeQuery("""
                        INSERT INTO chapter_favorite (user_id, chapter_id, favorited_at)
                        VALUES (:userId, :chapterId, CAST(:favoritedAt AS timestamp))
                        """)
                .setParameter("userId", userId)
                .setParameter("chapterId", chapterId)
                .setParameter("favoritedAt", favoritedAt)
                .executeUpdate();
    }

    private static long insert(Query statement) {
        return ((Number) statement.getSingleResult()).longValue();
    }
}
