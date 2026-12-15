package com.novelrealm.module.catalog.edition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.catalog.edition.EditionService.SourceAddress;

@DataJpaTest
@Import({PostgresContainerConfiguration.class, EditionService.class})
class EditionServiceTest {

    private static final String SOURCE = "chikari";
    private static final SourceAddress SAGA_AT_SOURCE = new SourceAddress(SOURCE, "saga", "en");
    private static final SourceFreshnessProjection FRESHNESS =
            new SourceFreshnessProjection(12, new BigDecimal("12"), Instant.parse("2026-11-02T08:00:00Z"));

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private EditionService editions;

    @Test
    void listsTheEditionsOfAWorkTheFirstStoredFirst() {
        long novelId = EditionRepositoryTest.novel(entities, "saga");
        EditionEntity first = entities.persist(new EditionEntity(novelId, SOURCE, "saga", "en"));
        EditionEntity second = entities.persist(new EditionEntity(novelId, "other", "saga", "fr"));

        assertThat(editions.editionsOf(novelId)).extracting(EditionResponse::id)
                .containsExactly(first.getId(), second.getId());
        assertThat(editions.defaultEditionOf(novelId)).isEqualTo(first.getId());
        assertThat(editions.requireEditionAt(novelId, "other").language()).isEqualTo("fr");
        assertThat(editions.editionsOf(-1L)).isEmpty();
    }

    @Test
    void readsAnEditionOrFailsWithItsCode() {
        long novelId = EditionRepositoryTest.novel(entities, "saga");
        EditionEntity stored = entities.persist(new EditionEntity(novelId, SOURCE, "saga", "en"));

        assertThat(editions.requireEdition(stored.getId()))
                .isEqualTo(new EditionResponse(stored.getId(), novelId, SOURCE, "saga", "en", null, null));
        assertThatThrownBy(() -> editions.requireEdition(-1L))
                .isInstanceOf(EditionNotFoundException.class)
                .extracting(exception -> ((EditionNotFoundException) exception).code().name())
                .isEqualTo("EDITION_NOT_FOUND");
    }

    @Test
    void aWorkWithoutAnEditionAtTheSourceHasNoneToGive() {
        long novelId = EditionRepositoryTest.novel(entities, "saga");

        assertThatThrownBy(() -> editions.defaultEditionOf(novelId)).isInstanceOf(EditionNotFoundException.class);
        assertThatThrownBy(() -> editions.requireEditionAt(novelId, SOURCE))
                .isInstanceOf(EditionNotFoundException.class);
    }

    @Test
    void recordsTheEditionOfASourceOnce() {
        long novelId = EditionRepositoryTest.novel(entities, "saga");

        EditionResponse first = editions.recordSourceEdition(novelId, SAGA_AT_SOURCE);
        EditionResponse again = editions.recordSourceEdition(novelId, SAGA_AT_SOURCE);

        assertThat(again).isEqualTo(first);
        assertThat(first.source()).isEqualTo(SOURCE);
        assertThat(first.address()).isEqualTo("saga");
        assertThat(editions.editionsOf(novelId)).hasSize(1);
    }

    @Test
    void aSourceTakesOverTheLegacyEditionOfAWorkWithItsId() {
        long novelId = EditionRepositoryTest.novel(entities, "saga");
        EditionEntity legacy = entities.persist(new EditionEntity(novelId, EditionService.LEGACY_SOURCE, "saga", "en"));

        EditionResponse recorded = editions.recordSourceEdition(novelId, new SourceAddress(SOURCE, "saga-novel", "en"));

        assertThat(recorded.id()).isEqualTo(legacy.getId());
        assertThat(recorded.source()).isEqualTo(SOURCE);
        assertThat(recorded.address()).isEqualTo("saga-novel");
        assertThat(editions.editionsOf(novelId)).singleElement().isEqualTo(recorded);
    }

    @Test
    void recordsWhatTheSourceAnnouncedAndWhenItWasChecked() {
        long novelId = EditionRepositoryTest.novel(entities, "saga");
        Long editionId = editions.recordSourceEdition(novelId, SAGA_AT_SOURCE).id();

        editions.recordFreshness(editionId, FRESHNESS);
        assertThat(editions.requireEdition(editionId).lastCheckedAt()).isNull();
        editions.markChecked(editionId);
        entities.flush();
        entities.clear();

        EditionEntity stored = Objects.requireNonNull(entities.find(EditionEntity.class, editionId));
        assertThat(stored.getFreshness().sameAs(FRESHNESS)).isTrue();
        assertThat(stored.getLastCheckedAt()).isNotNull();
        assertThat(editions.requireEdition(editionId).chapterCount()).isEqualTo(FRESHNESS.chapterCount());
    }

    @Test
    void trustsTheCheckOfAMemberOnlyOnceAnotherMemberCheckedTheEditionWithinTheHour() {
        long alice = member("alice");
        long bruno = member("bruno");
        Long editionId = editions.recordReported(EditionRepositoryTest.novel(entities, "saga"), SAGA_AT_SOURCE, alice)
                .id();

        editions.recordReportedFreshness(editionId, FRESHNESS, alice);
        editions.recordReportedFreshness(editionId, FRESHNESS, alice);
        assertThat(editions.requireEdition(editionId).lastCheckedAt()).isNull();

        editions.recordReportedFreshness(editionId, FRESHNESS, bruno);
        entities.flush();
        entities.clear();
        Instant trusted = editions.requireEdition(editionId).lastCheckedAt();
        assertThat(trusted).isNotNull();
        assertThat(editions.requireEdition(editionId).chapterCount()).isEqualTo(FRESHNESS.chapterCount());

        checkedAgo(editionId, alice, Duration.ofHours(2));
        editions.recordReportedFreshness(editionId, FRESHNESS, bruno);
        assertThat(editions.requireEdition(editionId).lastCheckedAt()).isEqualTo(trusted);
    }

    @Test
    void aMemberWhoDidNotCreateTheEditionRewritesItsSheetOnlyWithASecondMemberAndOnlyWhenDue() {
        long alice = member("alice");
        long bruno = member("bruno");
        long carla = member("carla");
        Duration interval = Duration.ofHours(6);
        Long editionId = editions.recordReported(EditionRepositoryTest.novel(entities, "saga"), SAGA_AT_SOURCE, alice)
                .id();

        assertThat(editions.agreeOnSheetChange(editionId, alice, "a", interval)).isFalse();
        reportedAgo(editionId, interval.plusMinutes(1));
        assertThat(editions.agreeOnSheetChange(editionId, bruno, "b", interval)).isFalse();
        assertThat(editions.agreeOnSheetChange(editionId, bruno, "b", interval)).isFalse();
        assertThat(editions.agreeOnSheetChange(editionId, carla, "c", interval)).isFalse();
        assertThat(editions.agreeOnSheetChange(editionId, bruno, "c", interval)).isTrue();
        assertThat(editions.agreeOnSheetChange(editionId, carla, "c", interval)).isFalse();
        reportedAgo(editionId, interval.plusMinutes(1));
        assertThat(editions.agreeOnSheetChange(editionId, alice, "a", interval)).isTrue();
        assertThat(editions.isCreatedBy(editionId, alice)).isTrue();
        assertThat(editions.isCreatedBy(editionId, bruno)).isFalse();
    }

    @Test
    void failsToRecordForAnUnknownEdition() {
        assertThatThrownBy(() -> editions.markChecked(-1L)).isInstanceOf(EditionNotFoundException.class);
        assertThatThrownBy(() -> editions.recordFreshness(-1L, FRESHNESS)).isInstanceOf(EditionNotFoundException.class);
    }

    private long member(String pseudo) {
        return ((Number) entities.getEntityManager()
                .createNativeQuery("""
                        INSERT INTO users (pseudo, email, provider, created_at, updated_at)
                        VALUES (:pseudo, :pseudo || '@example.com', 'LOCAL', now(), now()) RETURNING id
                        """)
                .setParameter("pseudo", pseudo)
                .getSingleResult()).longValue();
    }

    private void checkedAgo(Long editionId, long memberId, Duration age) {
        entities.flush();
        entities.getEntityManager()
                .createNativeQuery("UPDATE novel_editions SET reported_check_by = :member, "
                        + "reported_check_at = now() - make_interval(secs => :age) WHERE id = :id")
                .setParameter("member", memberId)
                .setParameter("age", age.toSeconds())
                .setParameter("id", editionId)
                .executeUpdate();
        entities.clear();
    }

    private void reportedAgo(Long editionId, Duration age) {
        entities.flush();
        entities.getEntityManager()
                .createNativeQuery("UPDATE novel_editions SET last_reported_at = now() - make_interval(secs => :age) "
                        + "WHERE id = :id")
                .setParameter("age", age.toSeconds())
                .setParameter("id", editionId)
                .executeUpdate();
        entities.clear();
    }

    @Test
    void aWorkKeepsItsOwnEditionAsDefaultWhenAMergeBringsInAnOlderOne() {
        long absorbed = EditionRepositoryTest.novel(entities, "absorbed");
        long kept = EditionRepositoryTest.novel(entities, "kept");
        EditionEntity older = entities.persist(new EditionEntity(absorbed, SOURCE, "absorbed", "en"));
        EditionEntity own = entities.persist(new EditionEntity(kept, "legacy", "kept", "en"));

        editions.moveEditions(absorbed, kept);
        entities.clear();

        assertThat(editions.editionsOf(kept)).extracting(EditionResponse::id)
                .containsExactly(own.getId(), older.getId());
        assertThat(editions.defaultEditionOf(kept)).isEqualTo(own.getId());
        assertThat(editions.requireEditionAt(kept, SOURCE).id()).isEqualTo(older.getId());
        assertThat(editions.editionsOf(absorbed)).isEmpty();
    }
}
