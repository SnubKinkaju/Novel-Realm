package com.novelrealm.module.catalog.edition;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.catalog.edition.EditionChapterService.EditionExtent;
import com.novelrealm.module.catalog.edition.EditionChapterService.ListedChapter;
import com.novelrealm.module.catalog.edition.EditionService.SourceAddress;

@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@Import({PostgresContainerConfiguration.class, EditionChapterService.class, EditionService.class})
class EditionChapterServiceTest {

    private static final Instant PUBLISHED = Instant.parse("2026-12-14T08:00:00Z");

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private EditionService editions;

    @Autowired
    private EditionChapterService editionChapters;

    private long reporter;

    @BeforeEach
    void signIn() {
        reporter = EditionRepositoryTest.member(entities, "reader");
    }

    @Test
    void storesTheReportedChaptersWithoutTextUnderTheirReporterAndKeepsTheFirstWriterOfAnAddress() {
        EditionResponse edition = edition("saga");

        List<EditionChapterProjection> stored = chapters(edition, 2);
        List<EditionChapterProjection> again = editionChapters.insert(edition.novelId(), edition.id(),
                List.of(new ReportedChapterRequest(3, "Other", null, "/saga/1", null, true)), reporter);
        entities.flush();

        assertThat(stored).extracting(EditionChapterProjection::address).containsExactly("/saga/1", "/saga/2");
        assertThat(stored.getFirst().sourceNumber()).isEqualByComparingTo("0.5");
        assertThat(again).isEmpty();
        assertThat(entities.getEntityManager()
                .createNativeQuery("SELECT title, reported_by, listed_late, published_at IS NOT NULL "
                        + "FROM chapters WHERE id = :id")
                .setParameter("id", stored.getFirst().id())
                .getSingleResult()).isEqualTo(new Object[] {"Chapter 1", reporter, false, true});
    }

    @Test
    void readsTheChaptersAtTheAddressesAskedAndTheExtentOfTheEdition() {
        EditionResponse edition = edition("saga");
        EditionResponse empty = edition("empty");
        List<EditionChapterProjection> stored = chapters(edition, 3);

        Map<String, EditionChapterProjection> held = editionChapters.chaptersAt(edition.id(),
                List.of("/saga/3", "/saga/9", "/saga/1"));

        assertThat(held).isEqualTo(stored.stream().filter(chapter -> !chapter.address().equals("/saga/2"))
                .collect(Collectors.toMap(EditionChapterProjection::address, Function.identity())));
        assertThat(editionChapters.chaptersAt(edition.id(), List.of())).isEmpty();
        assertThat(editionChapters.extentOf(edition.id())).isEqualTo(new EditionExtent(3, 3));
        assertThat(editionChapters.extentOf(empty.id())).isEqualTo(new EditionExtent(0, 0));
    }

    @Test
    void theChaptersAfterAnIdAreTheNextOnesByIdWithTheTimeTheyWereStored() {
        EditionResponse edition = edition("saga");
        List<Long> ids = chapters(edition, 3).stream().map(EditionChapterProjection::id).sorted().toList();
        Map<Long, Long> asked = new LinkedHashMap<>();
        asked.put(edition.id(), ids.getFirst());
        asked.put(-1L, 0L);

        List<ListedChapter> listed = editionChapters.chaptersAfterIds(asked, 10, 10);

        assertThat(listed).extracting(ListedChapter::id).containsExactly(ids.get(1), ids.get(2));
        assertThat(listed.getFirst()).satisfies(chapter -> {
            assertThat(chapter.editionId()).isEqualTo(edition.id());
            assertThat(chapter.ordinal()).isEqualTo(2);
            assertThat(chapter.number()).isEqualByComparingTo("1.5");
            assertThat(chapter.address()).isEqualTo("/saga/2");
            assertThat(chapter.publishedAt()).isEqualTo(PUBLISHED);
            assertThat(chapter.reportedAt()).isBetween(Instant.now().minusSeconds(60), Instant.now().plusSeconds(60));
        });

        assertThat(editionChapters.chaptersAfterIds(Map.of(edition.id(), 0L), 1, 10)).extracting(ListedChapter::id)
                .containsExactly(ids.getFirst());
        assertThat(editionChapters.chaptersAfterIds(Map.of(), 10, 10)).isEmpty();
    }

    @Test
    void theChaptersOfSeveralEditionsComeInTheOrderAskedUpToTheTotal() {
        EditionResponse saga = edition("saga");
        EditionResponse epic = edition("epic");
        List<Long> first = chapters(saga, 3).stream().map(EditionChapterProjection::id).sorted().toList();
        List<Long> second = chapters(epic, 3).stream().map(EditionChapterProjection::id).sorted().toList();
        Map<Long, Long> asked = new LinkedHashMap<>();
        asked.put(epic.id(), 0L);
        asked.put(saga.id(), 0L);

        List<ListedChapter> listed = editionChapters.chaptersAfterIds(asked, 10, 4);

        assertThat(listed).extracting(ListedChapter::id)
                .containsExactly(second.get(0), second.get(1), second.get(2), first.get(0));
    }

    @Test
    void readsTwoHundredEditionsInOneStatement() {
        EditionResponse first = edition("saga");
        entities.getEntityManager().createNativeQuery("""
                        INSERT INTO novel_editions (novel_id, source, address, language, created_at)
                        SELECT :novel, 'romans', '/many/' || n, 'fr', now() FROM generate_series(1, 199) AS n
                        """)
                .setParameter("novel", first.novelId())
                .executeUpdate();
        entities.getEntityManager().createNativeQuery("""
                        INSERT INTO chapters (novel_id, edition_id, chapter_number, title, address, created_at)
                        SELECT novel_id, id, n, 'Chapter ' || n, address || '/' || n, now()
                        FROM novel_editions, generate_series(1, 2) AS n WHERE novel_id = :novel
                        """)
                .setParameter("novel", first.novelId())
                .executeUpdate();
        Map<Long, Long> asked = editions.editionsOf(first.novelId()).stream()
                .collect(Collectors.toMap(EditionResponse::id, edition -> 0L));
        Statistics statistics = entities.getEntityManager().getEntityManagerFactory().unwrap(SessionFactory.class)
                .getStatistics();
        statistics.clear();

        List<ListedChapter> listed = editionChapters.chaptersAfterIds(asked, 1, 1_000);

        assertThat(asked).hasSize(200);
        assertThat(statistics.getPrepareStatementCount()).isOne();
        assertThat(listed).hasSize(200).extracting(ListedChapter::ordinal).containsOnly(1);
    }

    private EditionResponse edition(String slug) {
        long novelId = EditionRepositoryTest.novel(entities, slug);

        return editions.create(novelId, new SourceAddress("romans", "/" + slug, "fr"), reporter);
    }

    /** Chapters 1 to {@code count} of the edition, the source numbering each one less a half. */
    private List<EditionChapterProjection> chapters(EditionResponse edition, int count) {
        entities.flush();
        List<EditionChapterProjection> stored = editionChapters.insert(edition.novelId(), edition.id(),
                IntStream.rangeClosed(1, count)
                        .mapToObj(number -> new ReportedChapterRequest(number, "Chapter " + number,
                                BigDecimal.valueOf(number).subtract(new BigDecimal("0.5")),
                                edition.address() + "/" + number, PUBLISHED, false))
                        .toList(),
                reporter);
        entities.flush();

        return stored;
    }
}
