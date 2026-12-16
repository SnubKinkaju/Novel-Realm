package com.novelrealm.module.catalog.edition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

import com.novelrealm.PostgresContainerConfiguration;

@DataJpaTest
@Import(PostgresContainerConfiguration.class)
class EditionRepositoryTest {

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private EditionRepository editions;

    private long reporter;

    @BeforeEach
    void signIn() {
        reporter = member(entities, "reader");
    }

    @Test
    void anAddressOfASourceHoldsOneEditionWhileAnotherSourceMayUseIt() {
        long saga = novel(entities, "saga");
        long tale = novel(entities, "tale");
        editions.saveAndFlush(edition(saga, "romans", "saga"));

        editions.saveAndFlush(edition(tale, "other", "saga"));

        assertThat(editions.findBySourceAndAddress("other", "saga")).map(EditionEntity::getNovelId).contains(tale);
        assertThatThrownBy(() -> editions.saveAndFlush(edition(tale, "romans", "saga")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void aWorkHoldingAnEditionCannotBeDeleted() {
        long saga = novel(entities, "saga");
        editions.saveAndFlush(edition(saga, "romans", "saga"));

        assertThatThrownBy(() -> entities.getEntityManager().createNativeQuery("DELETE FROM novels WHERE id = :id")
                .setParameter("id", saga).executeUpdate()).hasMessageContaining("novel_editions_novel_id_fkey");
    }

    @Test
    void storesTheMemberWhoReportedTheEditionFirstAndWhenWithoutAnyChapterYet() {
        long saga = novel(entities, "saga");
        long id = editions.saveAndFlush(edition(saga, "romans", "saga")).getId();
        entities.clear();

        Object[] row = (Object[]) entities.getEntityManager()
                .createNativeQuery("SELECT reported_by, last_reported_at FROM novel_editions "
                        + "WHERE id = :id")
                .setParameter("id", id)
                .getSingleResult();

        assertThat(((Number) row[0]).longValue()).isEqualTo(reporter);
        assertThat(row[1]).isNotNull();
    }

    @Test
    void aMergeMovesTheEditionsOfTheAbsorbedWorkBehindThoseOfTheKeptWork() {
        long absorbed = novel(entities, "absorbed");
        long kept = novel(entities, "kept");
        EditionEntity older = editions.saveAndFlush(edition(absorbed, "romans", "absorbed"));
        EditionEntity own = editions.saveAndFlush(edition(kept, "other", "kept"));

        int moved = editions.moveToWork(absorbed, kept, Instant.parse("2026-12-14T10:00:00Z"));
        entities.clear();

        assertThat(moved).isOne();
        assertThat(editions.findAllOfWork(absorbed)).isEmpty();
        assertThat(editions.findAllOfWork(kept)).extracting(EditionEntity::getId)
                .containsExactly(own.getId(), older.getId());
    }

    private EditionEntity edition(long novelId, String source, String address) {
        return new EditionEntity(novelId, source, address, "fr", reporter);
    }

    /** A novel row for the editions to belong to: its entity is the novel sub-feature's own. */
    static long novel(TestEntityManager entities, String title) {
        return ((Number) entities.getEntityManager()
                .createNativeQuery("""
                        INSERT INTO novels (title, author, created_at, updated_at)
                        VALUES (:title, 'Author', now(), now()) RETURNING id
                        """)
                .setParameter("title", title)
                .getSingleResult()).longValue();
    }

    /** A member, for an edition or a chapter to name its reporter. */
    static long member(TestEntityManager entities, String pseudo) {
        return ((Number) entities.getEntityManager()
                .createNativeQuery("""
                        INSERT INTO users (pseudo, email, provider, created_at, updated_at)
                        VALUES (:pseudo, :pseudo || '@example.com', 'LOCAL', now(), now()) RETURNING id
                        """)
                .setParameter("pseudo", pseudo)
                .getSingleResult()).longValue();
    }
}
