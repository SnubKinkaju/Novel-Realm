package com.novelrealm.module.library.entry;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.novelrealm.PostgresContainerConfiguration;

@DataJpaTest
@Import(PostgresContainerConfiguration.class)
class LibraryEntryRepositoryTest {

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private LibraryEntryRepository entries;

    @Test
    void listsTheLibraryOfOneReaderWithTheLatestAdditionFirst() {
        long reader = reader("collector");
        long older = novel("older");
        long newer = novel("newer");
        follow(reader, older, "2026-01-01 10:00:00");
        follow(reader, newer, "2026-02-01 10:00:00");
        follow(reader("other"), older, "2026-03-01 10:00:00");

        List<LibraryEntryEntity> library = entries.findByUserIdOrderByAddedAtDesc(reader);

        assertThat(library).extracting(LibraryEntryEntity::getNovelId).containsExactly(newer, older);
        assertThat(library).extracting(LibraryEntryEntity::getStatus).containsOnly(ReadingStatus.READING);
        assertThat(entries.countByUserId(reader)).isEqualTo(2);
    }

    @Test
    void storesTheStatusAsItsNameAndTheAdditionTime() {
        long reader = reader("saver");
        long novel = novel("saved");
        entries.saveAndFlush(entry(reader, novel, ReadingStatus.PLAN_TO_READ));
        entities.clear();

        LibraryEntryEntity found = entries.findByUserIdAndNovelId(reader, novel).orElseThrow();

        assertThat(found.getStatus()).isEqualTo(ReadingStatus.PLAN_TO_READ);
        assertThat(found.getAddedAt()).isNotNull();
        assertThat(found.getNovelId()).isEqualTo(novel);
        assertThat(found.getEditionId()).isEqualTo(editionOf(novel));
    }

    @Test
    void findsTheReadersOfAnEditionInTheStatusesAsked() {
        long novel = novel("followed");
        long reading = reader("reading");
        long planning = reader("planning");
        long done = reader("done");
        long elsewhere = reader("elsewhere");
        entries.save(entry(reading, novel, ReadingStatus.READING));
        entries.save(entry(planning, novel, ReadingStatus.PLAN_TO_READ));
        entries.save(entry(done, novel, ReadingStatus.COMPLETED));
        entries.save(new LibraryEntryEntity(elsewhere, novel, secondEdition(novel), ReadingStatus.READING));
        entries.saveAndFlush(entry(reading, novel("other"), ReadingStatus.READING));

        List<Long> readers = entries.findUserIdsByEditionIdAndStatusIn(
                editionOf(novel), Set.of(ReadingStatus.READING, ReadingStatus.PLAN_TO_READ));

        assertThat(readers).containsExactlyInAnyOrder(reading, planning);
    }

    @Test
    void findsTheReadersOfAnEditionInTheStatusesAskedAndNotTheReadersOfAnotherEditionOfTheWork() {
        long novel = novel("two-editions");
        long first = editionOf(novel);
        long second = otherEdition(novel, "other-source");
        long reading = reader("edition-reader");
        long elsewhere = reader("other-edition-reader");
        entries.save(new LibraryEntryEntity(reading, novel, first, ReadingStatus.READING));
        entries.save(new LibraryEntryEntity(elsewhere, novel, second, ReadingStatus.READING));
        entries.saveAndFlush(new LibraryEntryEntity(reader("finished"), novel, first, ReadingStatus.COMPLETED));

        List<Long> readers = entries.findUserIdsByEditionIdAndStatusIn(
                first, Set.of(ReadingStatus.READING, ReadingStatus.PLAN_TO_READ));

        assertThat(readers).containsExactly(reading);
    }

    @Test
    void findsTheEditionsOfAReaderAmongThoseAsked() {
        long reader = reader("asker");
        long followed = novel("followed-one");
        long unasked = novel("unasked");
        long foreign = novel("foreign");
        entries.save(entry(reader, followed, ReadingStatus.READING));
        entries.save(entry(reader, unasked, ReadingStatus.PAUSED));
        entries.saveAndFlush(entry(reader("someone-else"), foreign, ReadingStatus.READING));

        List<Long> editions =
                entries.findEditionIdsOfUserAmong(reader, List.of(editionOf(followed), editionOf(foreign)));

        assertThat(editions).containsExactly(editionOf(followed));
    }

    private void follow(long userId, long novelId, String addedAt) {
        entities.getEntityManager()
                .createNativeQuery("""
                        INSERT INTO library_entry (user_id, novel_id, edition_id, status, added_at)
                        SELECT :userId, :novelId, id, 'READING', CAST(:addedAt AS timestamp)
                        FROM novel_editions WHERE novel_id = :novelId
                        """)
                .setParameter("userId", userId)
                .setParameter("novelId", novelId)
                .setParameter("addedAt", addedAt)
                .executeUpdate();
    }

    private long reader(String pseudo) {
        return insert("""
                INSERT INTO users (pseudo, email, provider, created_at, updated_at)
                VALUES (:name, :name || '@example.com', 'LOCAL', now(), now()) RETURNING id
                """, pseudo);
    }

    private LibraryEntryEntity entry(long userId, long novelId, ReadingStatus status) {
        return new LibraryEntryEntity(userId, novelId, editionOf(novelId), status);
    }

    /** A novel and its edition, the entries of the library naming both. */
    private long novel(String slug) {
        return insert("""
                WITH novel AS (
                    INSERT INTO novels (slug, title, author, description, status, created_at, updated_at)
                    VALUES (:name, 'Title ' || :name, 'Author', 'Description', 'ONGOING', now(), now()) RETURNING id)
                INSERT INTO novel_editions (novel_id, source, address, language)
                SELECT id, 'legacy', :name, 'en' FROM novel RETURNING novel_id
                """, slug);
    }

    /** Another edition of the work, at a source of its own. */
    private long otherEdition(long novelId, String source) {
        return ((Number) entities.getEntityManager()
                .createNativeQuery("""
                        INSERT INTO novel_editions (novel_id, source, address, language)
                        VALUES (:novelId, :source, '/novel', 'en') RETURNING id
                        """)
                .setParameter("novelId", novelId)
                .setParameter("source", source)
                .getSingleResult()).longValue();
    }

    private long editionOf(long novelId) {
        return ((Number) entities.getEntityManager()
                .createNativeQuery("SELECT min(id) FROM novel_editions WHERE novel_id = :novelId")
                .setParameter("novelId", novelId)
                .getSingleResult()).longValue();
    }

    /** Another edition of the novel, as a merge brings in. */
    private long secondEdition(long novelId) {
        return ((Number) entities.getEntityManager()
                .createNativeQuery("""
                        INSERT INTO novel_editions (novel_id, source, address, language, merged_at)
                        VALUES (:novelId, 'other', 'second-' || :novelId, 'en', now()) RETURNING id
                        """)
                .setParameter("novelId", novelId)
                .getSingleResult()).longValue();
    }

    private long insert(String statement, String name) {
        return ((Number) entities.getEntityManager()
                .createNativeQuery(statement)
                .setParameter("name", name)
                .getSingleResult()).longValue();
    }
}
