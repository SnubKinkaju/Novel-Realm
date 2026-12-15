package com.novelrealm.module.catalog.edition;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.catalog.edition.EditionNewsProjection.NewChapter;

@DataJpaTest
@Import({PostgresContainerConfiguration.class, EditionChapterService.class})
class EditionChapterServiceTest {

    private static final Instant PUBLISHED = Instant.parse("2026-12-14T08:00:00Z");

    /** A member who reported nothing. */
    private static final long NOBODY = -1L;

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private EditionRepository editions;

    @Autowired
    private EditionChapterService editionChapters;

    @Test
    void theNewsOfAnEditionAreItsChaptersAfterTheLastOneTheAppHoldsWithWhatItsSourceShowed() {
        EditionEntity edition = edition("saga");
        edition.setFreshness(new SourceFreshnessProjection(4, new BigDecimal("3.50"), PUBLISHED));
        Instant checked = Instant.parse("2026-12-14T09:00:00Z");
        edition.setLastCheckedAt(checked);
        chapters(edition, 4);

        EditionNewsProjection news = editionChapters.newsOf(NOBODY, Map.of(edition.getId(), 2), 10).getFirst();

        assertThat(news.editionId()).isEqualTo(edition.getId());
        assertThat(news.freshness().chapterCount()).isEqualTo(4);
        assertThat(news.lastCheckedAt()).isEqualTo(checked);
        assertThat(news.truncated()).isFalse();
        assertThat(news.chapters()).extracting(NewChapter::chapterNumber).containsExactly(3, 4);
        assertThat(news.chapters().getFirst()).satisfies(chapter -> {
            assertThat(chapter.sourceNumber()).isEqualByComparingTo("2.5");
            assertThat(chapter.title()).isEqualTo("Chapter 3");
            assertThat(chapter.address()).isEqualTo("/saga/3");
            assertThat(chapter.publishedAt()).isEqualTo(PUBLISHED);
        });
    }

    @Test
    void theNewsCutTheChaptersAtTheLimitAndSaySoWhenTheAppHoldsNone() {
        EditionEntity edition = edition("long");
        chapters(edition, 3);

        EditionNewsProjection news =
                editionChapters.newsOf(NOBODY, Map.of(edition.getId(), Integer.MIN_VALUE), 2).getFirst();

        assertThat(news.chapters()).extracting(NewChapter::chapterNumber).containsExactly(1, 2);
        assertThat(news.truncated()).isTrue();
    }

    @Test
    void theNewsFollowTheOrderAskedLeaveAnUnknownEditionOutAndAnswerAnEditionWithNothingNew() {
        EditionEntity first = edition("first");
        EditionEntity second = edition("second");
        chapters(first, 2);
        Map<Long, Integer> asked = new LinkedHashMap<>();
        asked.put(second.getId(), 0);
        asked.put(-1L, 0);
        asked.put(first.getId(), 2);

        List<EditionNewsProjection> news = editionChapters.newsOf(NOBODY, asked, 10);

        assertThat(news).extracting(EditionNewsProjection::editionId).containsExactly(second.getId(), first.getId());
        assertThat(news).allSatisfy(edition -> assertThat(edition.chapters()).isEmpty());
        assertThat(editionChapters.newsOf(NOBODY, Map.of(), 10)).isEmpty();
    }

    @Test
    void aChapterAnotherMemberAloneVouchesForIsNoNewsTillConfirmedAndAnAdministratorMayRemoveIt() {
        EditionEntity edition = edition("saga");
        chapters(edition, 2);
        long mallory = member("mallory");
        long nadia = member("nadia");
        List<EditionChapterProjection> made = editionChapters.addReportedChapters(edition.getNovelId(), edition.getId(),
                List.of(new ReportedChapterRequest(3, "Made up", null, "/saga/3", PUBLISHED, false)), mallory);
        entities.flush();

        assertThat(chaptersInNews(nadia, edition)).containsExactly(1, 2);
        assertThat(chaptersInNews(mallory, edition)).containsExactly(1, 2, 3);
        assertThat(made).singleElement().satisfies(chapter -> {
            assertThat(chapter.unconfirmedBy()).isEqualTo(mallory);
            assertThat(chapter.confirmed()).isFalse();
        });

        assertThat(editionChapters.removeUnconfirmedChapters(edition.getId())).isEqualTo(1);
        assertThat(editionChapters.chaptersOf(edition.getId())).extracting(EditionChapterProjection::chapterNumber)
                .containsExactly(1, 2);
    }

    @Test
    void aConfirmedChapterReachesEveryMemberAndARevisedOneStandsOnItsNewMember() {
        EditionEntity edition = edition("saga");
        long mallory = member("mallory");
        long nadia = member("nadia");
        List<EditionChapterProjection> made = editionChapters.addReportedChapters(edition.getNovelId(), edition.getId(),
                List.of(new ReportedChapterRequest(1, "Made up", null, "/saga/1", PUBLISHED, true),
                        new ReportedChapterRequest(2, "Two", BigDecimal.TWO, "/saga/2", PUBLISHED, false)), mallory);

        editionChapters.confirmReportedChapters(edition.getId(), List.of(made.get(1).id()));
        editionChapters.reviseReportedChapters(edition.getId(), Map.of(made.getFirst().id(),
                new ReportedChapterRequest(1, "One", BigDecimal.ONE, "/saga/1", null, false)), nadia);
        entities.flush();

        assertThat(editionChapters.chaptersOf(edition.getId())).containsExactlyInAnyOrder(
                new EditionChapterProjection(made.getFirst().id(), 1, "One", new BigDecimal("1.00"), "/saga/1", nadia,
                        true),
                new EditionChapterProjection(made.get(1).id(), 2, "Two", new BigDecimal("2.00"), "/saga/2", null,
                        false));
    }

    private List<Integer> chaptersInNews(long memberId, EditionEntity edition) {
        return editionChapters.newsOf(memberId, Map.of(edition.getId(), 0), 10).getFirst().chapters().stream()
                .map(NewChapter::chapterNumber)
                .toList();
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

    private EditionEntity edition(String slug) {
        long novelId = EditionRepositoryTest.novel(entities, slug);

        return editions.saveAndFlush(new EditionEntity(novelId, "romans", "/" + slug, "fr"));
    }

    /** Chapters 1 to {@code count} of the edition, the source numbering each one less a half. */
    private void chapters(EditionEntity edition, int count) {
        editionChapters.addReportedChapters(edition.getNovelId(), edition.getId(), IntStream.rangeClosed(1, count)
                .mapToObj(number -> new ReportedChapterRequest(number, "Chapter " + number,
                        BigDecimal.valueOf(number).subtract(new BigDecimal("0.5")), "/" + slug(edition) + "/" + number,
                        PUBLISHED, false))
                .toList(), null);
        entities.flush();
    }

    private static String slug(EditionEntity edition) {
        return edition.getAddress().substring(1);
    }
}
