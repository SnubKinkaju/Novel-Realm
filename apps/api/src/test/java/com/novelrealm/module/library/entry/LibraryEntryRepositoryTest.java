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
        entries.saveAndFlush(new LibraryEntryEntity(reader, novel, ReadingStatus.PLAN_TO_READ));
        entities.clear();

        LibraryEntryEntity found = entries.findByUserIdAndNovelId(reader, novel).orElseThrow();

        assertThat(found.getStatus()).isEqualTo(ReadingStatus.PLAN_TO_READ);
        assertThat(found.getAddedAt()).isNotNull();
        assertThat(entries.existsByUserIdAndNovelId(reader, novel)).isTrue();
    }

    @Test
    void findsTheReadersOfANovelInTheStatusesAsked() {
        long novel = novel("followed");
        long reading = reader("reading");
        long planning = reader("planning");
        long done = reader("done");
        entries.save(new LibraryEntryEntity(reading, novel, ReadingStatus.READING));
        entries.save(new LibraryEntryEntity(planning, novel, ReadingStatus.PLAN_TO_READ));
        entries.save(new LibraryEntryEntity(done, novel, ReadingStatus.COMPLETED));
        entries.saveAndFlush(new LibraryEntryEntity(reading, novel("other"), ReadingStatus.READING));

        List<Long> readers = entries.findUserIdsByNovelIdAndStatusIn(
                novel, Set.of(ReadingStatus.READING, ReadingStatus.PLAN_TO_READ));

        assertThat(readers).containsExactlyInAnyOrder(reading, planning);
    }

    private void follow(long userId, long novelId, String addedAt) {
        entities.getEntityManager()
                .createNativeQuery("""
                        INSERT INTO library_entry (user_id, novel_id, status, added_at)
                        VALUES (:userId, :novelId, 'READING', CAST(:addedAt AS timestamp))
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

    private long novel(String slug) {
        return insert("""
                INSERT INTO novels (slug, title, author, description, status, created_at, updated_at)
                VALUES (:name, 'Title ' || :name, 'Author', 'Description', 'ONGOING', now(), now()) RETURNING id
                """, slug);
    }

    private long insert(String statement, String name) {
        return ((Number) entities.getEntityManager()
                .createNativeQuery(statement)
                .setParameter("name", name)
                .getSingleResult()).longValue();
    }
}
