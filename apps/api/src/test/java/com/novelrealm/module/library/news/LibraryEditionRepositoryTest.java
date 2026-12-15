package com.novelrealm.module.library.news;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.catalog.novel.NovelStatus;
import com.novelrealm.module.library.news.LibraryEditionRepository.Followed;

@DataJpaTest
@Import({PostgresContainerConfiguration.class, LibraryEditionRepository.class})
class LibraryEditionRepositoryTest {

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private LibraryEditionRepository libraryEditions;

    @Test
    void listsTheLibraryByTitleWithTheShelvesAndTheChaptersOfTheEditionEachNovelIsFollowedThrough() {
        long member = member("updater");
        long saga = novel("Saga", "ONGOING");
        long empty = novel("Empty", "COMPLETED");
        long followed = otherEdition(saga);
        follow(member, saga, followed);
        follow(member, empty, editionOf(empty));
        List<Long> chapters = chapters(saga, followed, 3);
        chapters(saga, editionOf(saga), 5);
        read(member, chapters.getFirst());
        long shelf = shelf(member, "Weekly");
        shelve(member, shelf, saga);

        List<Followed> library = libraryEditions.followedBy(member);

        assertThat(library).containsExactly(
                new Followed(empty, editionOf(empty), "Empty", NovelStatus.COMPLETED, List.of(), 0, 0, null),
                new Followed(saga, followed, "Saga", NovelStatus.ONGOING, List.of(shelf), 3, 1, 3));
    }

    @Test
    void leavesOutTheLibraryOfAnotherMember() {
        long member = member("alone");
        long theirs = novel("Theirs", "ONGOING");
        follow(member("neighbour"), theirs, editionOf(theirs));

        assertThat(libraryEditions.followedBy(member)).isEmpty();
    }

    private long member(String pseudo) {
        return jdbc.sql("""
                INSERT INTO users (pseudo, email, provider, created_at, updated_at)
                VALUES (:name, :name || '@example.com', 'LOCAL', now(), now()) RETURNING id
                """).param("name", pseudo).query(Long.class).single();
    }

    /** A novel and the edition stored with it. */
    private long novel(String title, String status) {
        return jdbc.sql("""
                WITH novel AS (
                    INSERT INTO novels (title, author, description, status, created_at, updated_at)
                    VALUES (:title, 'Author', '', :status, now(), now()) RETURNING id)
                INSERT INTO novel_editions (novel_id, source, address, language)
                SELECT id, 'legacy', '/' || id, 'en' FROM novel RETURNING novel_id
                """).param("title", title).param("status", status).query(Long.class).single();
    }

    private long otherEdition(long novelId) {
        return jdbc.sql("""
                INSERT INTO novel_editions (novel_id, source, address, language, merged_at)
                VALUES (:novel, 'romans', '/other-' || :novel, 'fr', now()) RETURNING id
                """).param("novel", novelId).query(Long.class).single();
    }

    private long editionOf(long novelId) {
        return jdbc.sql("SELECT min(id) FROM novel_editions WHERE novel_id = :novel")
                .param("novel", novelId).query(Long.class).single();
    }

    private void follow(long member, long novelId, long edition) {
        jdbc.sql("""
                INSERT INTO library_entry (user_id, novel_id, edition_id, status, added_at)
                VALUES (:member, :novel, :edition, 'READING', now())
                """).param("member", member).param("novel", novelId).param("edition", edition).update();
    }

    private List<Long> chapters(long novelId, long editionId, int count) {
        return IntStream.rangeClosed(1, count).mapToObj(number -> jdbc.sql("""
                INSERT INTO chapters (novel_id, edition_id, chapter_number, title, content, created_at, updated_at)
                VALUES (:novel, :edition, :number, 'Chapter', '', now(), now()) RETURNING id
                """).param("novel", novelId).param("edition", editionId).param("number", number)
                .query(Long.class).single()).toList();
    }

    private void read(long member, long chapterId) {
        jdbc.sql("""
                INSERT INTO chapter_progress (user_id, chapter_id, is_read, read_at)
                VALUES (:member, :chapter, true, now())
                """).param("member", member).param("chapter", chapterId).update();
    }

    private long shelf(long member, String name) {
        return jdbc.sql("INSERT INTO categories (user_id, name) VALUES (:member, :name) RETURNING id")
                .param("member", member).param("name", name).query(Long.class).single();
    }

    private void shelve(long member, long shelf, long novelId) {
        jdbc.sql("INSERT INTO category_novel (category_id, novel_id, user_id) VALUES (:shelf, :novel, :member)")
                .param("shelf", shelf).param("novel", novelId).param("member", member).update();
    }
}
