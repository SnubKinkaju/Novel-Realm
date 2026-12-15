package com.novelrealm.module.catalog.edition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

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

    @Test
    void anAddressOfASourceHoldsOneEditionWhileAnotherSourceMayUseIt() {
        long saga = novel(entities, "saga");
        long tale = novel(entities, "tale");
        editions.saveAndFlush(new EditionEntity(saga, "chikari", "saga", "en"));

        editions.saveAndFlush(new EditionEntity(tale, "other", "saga", "en"));

        assertThatThrownBy(() -> editions.saveAndFlush(new EditionEntity(tale, "chikari", "saga", "en")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void theEditionsOfAWorkGoWithIt() {
        long saga = novel(entities, "saga");
        long kept = novel(entities, "kept");
        editions.saveAndFlush(new EditionEntity(saga, "chikari", "saga", "en"));
        editions.saveAndFlush(new EditionEntity(kept, "chikari", "kept", "en"));

        entities.getEntityManager().createNativeQuery("DELETE FROM novels WHERE id = :id")
                .setParameter("id", saga).executeUpdate();
        entities.clear();

        assertThat(editions.findAllOfWork(saga)).isEmpty();
        assertThat(editions.findAllOfWork(kept)).hasSize(1);
    }

    @Test
    void findsTheFirstEditionOfAWorkAndItsEditionAtASource() {
        long saga = novel(entities, "saga");
        EditionEntity first = editions.saveAndFlush(new EditionEntity(saga, "legacy", "saga", "en"));
        EditionEntity second = editions.saveAndFlush(new EditionEntity(saga, "chikari", "saga", "en"));

        assertThat(editions.findAllOfWork(saga)).extracting(EditionEntity::getId)
                .containsExactly(first.getId(), second.getId());
        assertThat(editions.findFirstByNovelIdAndSourceOrderByIdAsc(saga, "chikari")).map(EditionEntity::getId)
                .contains(second.getId());
        assertThat(editions.findFirstByNovelIdAndSourceOrderByIdAsc(saga, "other")).isEmpty();
    }

    @Test
    void aMergeMovesTheEditionsOfTheAbsorbedWorkBehindThoseOfTheKeptWork() {
        long absorbed = novel(entities, "absorbed");
        long kept = novel(entities, "kept");
        EditionEntity older = editions.saveAndFlush(new EditionEntity(absorbed, "chikari", "absorbed", "en"));
        EditionEntity own = editions.saveAndFlush(new EditionEntity(kept, "legacy", "kept", "en"));

        int moved = editions.moveToWork(absorbed, kept, Instant.parse("2026-12-14T10:00:00Z"));
        entities.clear();

        assertThat(moved).isOne();
        assertThat(editions.findAllOfWork(absorbed)).isEmpty();
        assertThat(editions.findAllOfWork(kept)).extracting(EditionEntity::getId)
                .containsExactly(own.getId(), older.getId());
    }

    /** A novel row for the editions to belong to: its entity is the novel sub-feature's own. */
    static long novel(TestEntityManager entities, String slug) {
        return ((Number) entities.getEntityManager()
                .createNativeQuery("""
                        INSERT INTO novels (slug, title, author, description, status, created_at, updated_at)
                        VALUES (:slug, :slug, 'Author', '', 'ONGOING', now(), now()) RETURNING id
                        """)
                .setParameter("slug", slug)
                .getSingleResult()).longValue();
    }
}
