package com.novelrealm.module.catalog.edition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Collection;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.novelrealm.PostgresContainerConfiguration;

/**
 * The catalogue only grows: a chapter someone wrote about, and a work or an edition that holds anything, cannot be
 * deleted, so that no delete takes a member's writing with it. {@link Works} removes what a test created, in the order
 * this rule asks.
 */
@DataJpaTest
@Import(PostgresContainerConfiguration.class)
public class CatalogueRetentionGateTest {

    @Autowired
    private JdbcClient jdbc;

    private long writer;
    private long novel;
    private long chapter;

    @BeforeEach
    void commentedChapter() {
        writer = jdbc.sql("""
                INSERT INTO users (pseudo, email, created_at, updated_at)
                VALUES ('retention', 'retention@catalogue.test', now(), now()) RETURNING id
                """).query(Long.class).single();
        novel = jdbc.sql("""
                INSERT INTO novels (title, author, created_at, updated_at)
                VALUES ('Kept', 'Author', now(), now()) RETURNING id
                """).query(Long.class).single();
        long edition = jdbc.sql("""
                INSERT INTO novel_editions (novel_id, source, address, language) VALUES (?, 'romans', '/kept', 'fr')
                RETURNING id
                """).param(novel).query(Long.class).single();
        chapter = jdbc.sql("""
                INSERT INTO chapters (novel_id, edition_id, chapter_number, title, address, created_at)
                VALUES (?, ?, 1, 'One', '/kept/1', now()) RETURNING id
                """).params(novel, edition).query(Long.class).single();
        jdbc.sql("""
                INSERT INTO chapter_comment (chapter_id, user_id, body, created_at, updated_at)
                VALUES (?, ?, 'Kept forever', now(), now())
                """).params(chapter, writer).update();
    }

    @Test
    void aChapterSomeoneWroteAboutCannotBeDeleted() {
        assertThatThrownBy(() -> jdbc.sql("DELETE FROM chapters WHERE id = ?").param(chapter).update())
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chapter_comment_chapter_id_fkey");
    }

    @Test
    void aWorkThatHoldsChaptersCannotBeDeleted() {
        assertThatThrownBy(() -> jdbc.sql("DELETE FROM novels WHERE id = ?").param(novel).update())
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void theRemovalOfATestTakesTheWorkAndWhatWasWrittenAboutIt() {
        Works.remove(jdbc, List.of(novel));

        assertThat(jdbc.sql("SELECT count(*) FROM novels WHERE id = ?").param(novel).query(Long.class).single()).isZero();
        assertThat(jdbc.sql("SELECT count(*) FROM chapter_comment WHERE user_id = ?").param(writer).query(Long.class)
                .single()).isZero();
    }

    /** Removes works a test created, which the catalogue never deletes itself, with every row that names them. */
    public static final class Works {

        private static final String CHAPTERS = "(SELECT id FROM chapters WHERE novel_id IN (:ids))";

        private static final List<String> STEPS = List.of(
                "DELETE FROM social_post WHERE novel_id IN (:ids) OR chapter_id IN " + CHAPTERS,
                "DELETE FROM notification WHERE novel_id IN (:ids) OR chapter_id IN " + CHAPTERS,
                "DELETE FROM chapter_comment WHERE chapter_id IN " + CHAPTERS,
                "DELETE FROM passage_annotation WHERE chapter_id IN " + CHAPTERS,
                "DELETE FROM review WHERE novel_id IN (:ids)",
                "DELETE FROM social_showcase WHERE novel_id IN (:ids)",
                "DELETE FROM chapters WHERE novel_id IN (:ids)",
                "DELETE FROM novel_editions WHERE novel_id IN (:ids)",
                "DELETE FROM novels WHERE id IN (:ids)");

        private Works() {
        }

        public static void remove(JdbcClient jdbc, Collection<Long> novels) {
            if (novels.isEmpty()) {
                return;
            }

            STEPS.forEach(step -> jdbc.sql(step).param("ids", novels).update());
        }

        /** Removes the works whose title is one of these. */
        public static void removeByTitle(JdbcClient jdbc, String... titles) {
            remove(jdbc, jdbc.sql("SELECT id FROM novels WHERE title IN (:titles)").param("titles", List.of(titles))
                    .query((row, index) -> row.getLong(1)).list());
        }
    }
}
