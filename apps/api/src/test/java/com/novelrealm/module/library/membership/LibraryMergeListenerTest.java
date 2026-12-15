package com.novelrealm.module.library.membership;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.catalog.merge.WorksMergedEvent;

@DataJpaTest
@Import({PostgresContainerConfiguration.class, LibraryMergeListener.class})
class LibraryMergeListenerTest {

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private LibraryMergeListener listener;

    private long kept;
    private long absorbed;
    private long keptEdition;
    private long absorbedEdition;

    @BeforeEach
    void works() {
        kept = work("kept");
        absorbed = work("absorbed");
        keptEdition = editionOf(kept);
        absorbedEdition = editionOf(absorbed);
    }

    @Test
    void aMemberOfBothKeepsTheEntryOfTheEditionTheyReadFurtherIn() {
        long reader = member("further");
        follow(reader, kept, keptEdition, "PAUSED");
        follow(reader, absorbed, absorbedEdition, "READING");
        read(reader, keptEdition, 1);
        read(reader, absorbedEdition, 2);

        listener.onWorksMerged(new WorksMergedEvent(kept, absorbed));

        assertThat(entriesOf(reader)).containsExactly(Map.of("novel_id", kept, "edition_id", absorbedEdition,
                "status", "READING"));
    }

    @Test
    void aMemberWhoReadAsFarInBothKeepsTheEntryOfTheKeptWork() {
        long reader = member("tie");
        follow(reader, kept, keptEdition, "PAUSED");
        follow(reader, absorbed, absorbedEdition, "READING");
        read(reader, keptEdition, 1);
        read(reader, absorbedEdition, 1);

        listener.onWorksMerged(new WorksMergedEvent(kept, absorbed));

        assertThat(entriesOf(reader)).containsExactly(Map.of("novel_id", kept, "edition_id", keptEdition,
                "status", "PAUSED"));
    }

    @Test
    void aMemberOfTheAbsorbedWorkAloneFollowsTheKeptWorkInTheSameEdition() {
        long reader = member("absorbed");
        follow(reader, absorbed, absorbedEdition, "COMPLETED");

        listener.onWorksMerged(new WorksMergedEvent(kept, absorbed));

        assertThat(entriesOf(reader)).containsExactly(Map.of("novel_id", kept, "edition_id", absorbedEdition,
                "status", "COMPLETED"));
    }

    @Test
    void theShelvesHoldTheKeptWorkWhereverTheyHeldEither() {
        long reader = member("shelves");
        follow(reader, kept, keptEdition, "READING");
        follow(reader, absorbed, absorbedEdition, "READING");
        long both = shelf(reader, "Both");
        long absorbedOnly = shelf(reader, "Absorbed only");
        shelve(both, kept, reader);
        shelve(both, absorbed, reader);
        shelve(absorbedOnly, absorbed, reader);

        listener.onWorksMerged(new WorksMergedEvent(kept, absorbed));

        assertThat(jdbc.sql("SELECT category_id FROM category_novel WHERE user_id = ? AND novel_id = ?")
                .params(reader, kept).query(Long.class).list()).containsExactlyInAnyOrder(both, absorbedOnly);
        assertThat(jdbc.sql("SELECT count(*) FROM category_novel WHERE novel_id = ?")
                .param(absorbed).query(Long.class).single()).isZero();
    }

    private List<Map<String, @Nullable Object>> entriesOf(long reader) {
        return jdbc.sql("SELECT novel_id, edition_id, status FROM library_entry WHERE user_id = ?")
                .param(reader).query().listOfRows();
    }

    private long member(String pseudo) {
        return jdbc.sql("""
                INSERT INTO users (pseudo, email, created_at, updated_at)
                VALUES (?, ? || '@merge.test', now(), now()) RETURNING id
                """).params(pseudo, pseudo).query(Long.class).single();
    }

    /** A work, its edition and three chapters in it. */
    private long work(String slug) {
        return jdbc.sql("""
                WITH novel AS (
                    INSERT INTO novels (slug, title, author, description, status, created_at, updated_at)
                    VALUES (?, ?, 'Author', '', 'ONGOING', now(), now()) RETURNING id),
                edition AS (
                    INSERT INTO novel_editions (novel_id, source, address, language)
                    SELECT id, 'legacy', ?, 'en' FROM novel RETURNING id, novel_id)
                INSERT INTO chapters (novel_id, edition_id, chapter_number, title, content, created_at, updated_at)
                SELECT novel_id, id, number, 'Chapter', 'Text', now(), now()
                FROM edition, generate_series(1, 3) AS number RETURNING novel_id
                """).params(slug, slug, slug).query(Long.class).list().getFirst();
    }

    private long editionOf(long work) {
        return jdbc.sql("SELECT id FROM novel_editions WHERE novel_id = ?").param(work).query(Long.class).single();
    }

    private void follow(long reader, long work, long edition, String status) {
        jdbc.sql("""
                INSERT INTO library_entry (user_id, novel_id, edition_id, status, added_at)
                VALUES (?, ?, ?, ?, now())
                """).params(reader, work, edition, status).update();
    }

    /** Marks the first chapters of the edition read. */
    private void read(long reader, long edition, int chapters) {
        jdbc.sql("""
                INSERT INTO chapter_progress (user_id, chapter_id, is_read, read_at)
                SELECT ?, id, true, now() FROM chapters WHERE edition_id = ? AND chapter_number <= ?
                """).params(reader, edition, chapters).update();
    }

    private long shelf(long reader, String name) {
        return jdbc.sql("INSERT INTO categories (user_id, name) VALUES (?, ?) RETURNING id")
                .params(reader, name).query(Long.class).single();
    }

    private void shelve(long shelf, long work, long reader) {
        jdbc.sql("INSERT INTO category_novel (category_id, novel_id, user_id) VALUES (?, ?, ?)")
                .params(shelf, work, reader).update();
    }
}
