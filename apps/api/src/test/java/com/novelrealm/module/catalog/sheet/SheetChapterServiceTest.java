package com.novelrealm.module.catalog.sheet;

import static com.novelrealm.module.catalog.sheet.SheetServiceTest.ADDRESS;
import static com.novelrealm.module.catalog.sheet.SheetServiceTest.SOURCE;
import static com.novelrealm.module.catalog.sheet.SheetServiceTest.chapter;
import static com.novelrealm.module.catalog.sheet.SheetServiceTest.report;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.account.throttle.AttemptThrottleService;
import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.catalog.chapter.ChapterIndexService;
import com.novelrealm.module.catalog.edition.EditionChapterService;
import com.novelrealm.module.catalog.edition.EditionResponse;
import com.novelrealm.module.catalog.edition.EditionService;
import com.novelrealm.module.catalog.edition.EditionService.SourceAddress;
import com.novelrealm.module.catalog.merge.WorkMergeLogService;
import com.novelrealm.module.catalog.novel.CatalogImportService;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.novel.ReportedNovelRequest;
import com.novelrealm.module.catalog.sheet.SheetReportRequest.SheetChapterRequest;
import com.novelrealm.module.catalog.sheet.SheetReportResponse.ReportedChapterResponse;

@DataJpaTest
@RecordApplicationEvents
@Import({PostgresContainerConfiguration.class, SheetEditionService.class, SheetChapterService.class,
        EditionService.class, EditionChapterService.class, CatalogImportService.class, ChapterCatalogService.class,
        ChapterIndexService.class, WorkMergeLogService.class, NovelCatalogService.class})
class SheetChapterServiceTest {

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private SheetEditionService sheetEditions;

    @Autowired
    private SheetChapterService sheetChapters;

    @Autowired
    private CatalogImportService catalog;

    @Autowired
    private EditionService editions;

    @Autowired
    private ApplicationEvents published;

    @MockitoBean
    private AttemptThrottleService throttle;

    private long reporterId;

    @BeforeEach
    void member() {
        reporterId = SheetServiceTest.member(entities, "reader");
    }

    @Test
    void numbersTheChaptersOfANewEditionInTheOrderOfTheReportKeepingTheDecimals() {
        SheetReportResponse first = add(List.of(chapter("prologue", "Prologue", null), chapter("1", "One", "1"),
                chapter("1-5", "One and a half", "1.5"), chapter("2", "Two", "2")));

        assertThat(first.chapters()).extracting(ReportedChapterResponse::chapterNumber).containsExactly(1, 2, 3, 4);
        assertThat(first.chapters()).extracting(ReportedChapterResponse::sourceNumber)
                .usingElementComparator(SheetChapterServiceTest::compareNumbers)
                .containsExactly(null, BigDecimal.ONE, new BigDecimal("1.5"), new BigDecimal("2"));
    }

    @Test
    void marksLateANewChapterTheReportListsBeforeChaptersTheEditionHeldAndAnnouncesNothingOfIt() {
        add(List.of(chapter("1", "One", "1"), chapter("3", "Three", "3")));

        SheetReportResponse later = add(List.of(chapter("1", "One", "1"), chapter("2", "Two", "2"),
                chapter("3", "Three", "3")));

        assertThat(later.chapters()).extracting(ReportedChapterResponse::chapterNumber).containsExactly(1, 3, 2);
        assertThat(column("SELECT address || ' ' || listed_late FROM chapters WHERE edition_id = :id "
                + "ORDER BY chapter_number", later.editionId()))
                .containsExactly(ADDRESS + "/1 false", ADDRESS + "/3 false", ADDRESS + "/2 true");
        assertThat(published.stream(ChaptersReportedEvent.class)).isEmpty();
    }

    @Test
    void aChapterAnotherMemberAddsStaysTheirsAndSilentUntilASecondMemberListsItAsTheyDid() {
        add(List.of(chapter("1", "One", "1"), chapter("2", "Two", "2")));
        long mallory = SheetServiceTest.member(entities, "mallory");
        long nadia = SheetServiceTest.member(entities, "nadia");

        SheetReportResponse alone = add(List.of(chapter("3", "Three", "3")), mallory);

        assertThat(single("SELECT unconfirmed_by FROM chapters WHERE id = :id", alone.chapters().getFirst().id()))
                .isEqualTo(mallory);
        assertThat(editions.requireEdition(alone.editionId()).chapterCount()).isEqualTo(2);
        assertThat(published.stream(ChaptersReportedEvent.class)).isEmpty();

        SheetReportResponse confirmed = add(List.of(chapter("3", "Three", "3")), nadia);

        assertThat(confirmed.added()).isZero();
        assertThat(single("SELECT unconfirmed_by FROM chapters WHERE id = :id", alone.chapters().getFirst().id()))
                .isNull();
        assertThat(editions.requireEdition(alone.editionId()).chapterCount()).isEqualTo(3);
        assertThat(published.stream(ChaptersReportedEvent.class)).singleElement().satisfies(event -> {
            assertThat(event.reporterId()).isEqualTo(nadia);
            assertThat(event.firstChapterId()).isEqualTo(alone.chapters().getFirst().id());
        });
    }

    @Test
    void aSecondMemberWhoListsAChapterOtherwiseMakesItTheirsAsTheyListedIt() {
        add(List.of(chapter("1", "One", "1"), chapter("2", "Two", "2")));
        long mallory = SheetServiceTest.member(entities, "mallory");
        long nadia = SheetServiceTest.member(entities, "nadia");
        long oscar = SheetServiceTest.member(entities, "oscar");
        SheetReportResponse made = add(List.of(chapter("3", "Slur", "99999999.99")), mallory);

        add(List.of(chapter("3", "Three", "3")), nadia);

        assertThat(row("SELECT title, source_number, unconfirmed_by FROM chapters WHERE id = :id",
                made.chapters().getFirst().id())).containsExactly("Three", new BigDecimal("3.00"), nadia);
        assertThat(published.stream(ChaptersReportedEvent.class)).isEmpty();

        add(List.of(chapter("3", "Three", "3")), oscar);

        assertThat(single("SELECT unconfirmed_by FROM chapters WHERE id = :id", made.chapters().getFirst().id()))
                .isNull();
        assertThat(published.stream(ChaptersReportedEvent.class)).singleElement()
                .satisfies(event -> assertThat(event.numbers()).usingElementComparator(
                        SheetChapterServiceTest::compareNumbers).containsExactly(new BigDecimal("3")));
    }

    @Test
    void aMadeUpChapterOfAnotherMemberNeitherStopsTheNewsNorMovesTheEdition() {
        add(List.of(chapter("1", "One", "1"), chapter("2", "Two", "2")));
        long mallory = SheetServiceTest.member(entities, "mallory");
        add(List.of(chapter("fake", "Fake", "99999999.99")), mallory);

        SheetReportResponse later = add(List.of(chapter("3", "Three", "3")));

        assertThat(editions.requireEdition(later.editionId()).chapterCount()).isEqualTo(3);
        assertThat(single("SELECT latest_number FROM novel_editions WHERE id = :id", later.editionId()))
                .isEqualTo(new BigDecimal("3.00"));
        assertThat(published.stream(ChaptersReportedEvent.class)).singleElement()
                .satisfies(event -> assertThat(event.firstChapterId()).isEqualTo(later.chapters().getFirst().id()));
    }

    @Test
    void takesADateOfPublicationToComeAsTheTimeOfTheReport() {
        SheetReportResponse added = add(List.of(new SheetChapterRequest(ADDRESS + "/1", "One", BigDecimal.ONE,
                Instant.parse("2100-01-01T00:00:00Z"))));

        assertThat(single("SELECT abs(extract(epoch FROM published_at - clock_timestamp())) < 60 FROM chapters "
                + "WHERE id = :id", added.chapters().getFirst().id())).isEqualTo(true);
    }

    @Test
    void numbersTheChaptersALaterReportAddsAfterTheLastOne() {
        add(List.of(chapter("1", "One", "1"), chapter("3", "Three", "3")));

        SheetReportResponse later = add(List.of(chapter("2", "Two", "2"), chapter("4", "Four", "4")));

        assertThat(later.added()).isEqualTo(2);
        assertThat(later.chapters()).extracting(ReportedChapterResponse::chapterNumber).containsExactly(3, 4);
    }

    @Test
    void givesItsAddressToTheChapterOfTheSameNumberStoredBeforeTheReports() {
        EditionResponse edition = ingested(List.of(1, 2));

        SheetReportResponse report = sheetChapters.add(
                new SheetEditionService.ReportedEdition(edition, false, false, false),
                List.of(chapter("1", "One", "1.00"), chapter("2", "Two", "2"), chapter("3", "Three", "3")), reporterId);

        assertThat(report.added()).isEqualTo(1);
        assertThat(report.chapters()).extracting(ReportedChapterResponse::chapterNumber).containsExactly(1, 2, 3);
        entities.flush();
        assertThat(entities.getEntityManager()
                .createNativeQuery("SELECT address, content FROM chapters WHERE edition_id = :id "
                        + "ORDER BY chapter_number")
                .setParameter("id", edition.id())
                .getResultList())
                .extracting(row -> ((Object[]) row)[0], row -> ((Object[]) row)[1])
                .containsExactly(tuple(ADDRESS + "/1", "Text of 1"), tuple(ADDRESS + "/2", "Text of 2"),
                        tuple(ADDRESS + "/3", ""));
    }

    @Test
    void onASourceTheIngestionImportsAReportStoresNoChapterAndAnswersThoseTheEditionHolds() {
        EditionResponse edition = ingested(List.of(1, 2));
        entities.getEntityManager()
                .createNativeQuery("""
                        UPDATE chapters SET address = :address WHERE edition_id = :id AND chapter_number = 1
                        """)
                .setParameter("address", ADDRESS + "/1")
                .setParameter("id", edition.id())
                .executeUpdate();

        SheetReportResponse report = sheetChapters.add(
                new SheetEditionService.ReportedEdition(edition, false, true, false),
                List.of(chapter("1", "One", "1"), chapter("2", "Two", "2"), chapter("2-5", "Interlude", "2.5"),
                        chapter("3", "Three", "3")), reporterId);

        assertThat(report.added()).isZero();
        assertThat(report.chapters())
                .extracting(ReportedChapterResponse::address, ReportedChapterResponse::chapterNumber)
                .containsExactly(tuple(ADDRESS + "/1", 1), tuple(ADDRESS + "/2", 2));
        assertThat(editions.requireEdition(edition.id())).isEqualTo(edition);
        assertThat(published.stream(ChaptersReportedEvent.class)).isEmpty();
        entities.flush();
        assertThat(entities.getEntityManager()
                .createNativeQuery("SELECT address FROM chapters WHERE edition_id = :id ORDER BY chapter_number")
                .setParameter("id", edition.id())
                .getResultList())
                .containsExactly(ADDRESS + "/1", ADDRESS + "/2");
    }

    @Test
    void announcesTheChaptersPastTheLatestOneOnceWithTheirReporter() {
        add(List.of(chapter("1", "One", "1"), chapter("3", "Three", "3")));

        SheetReportResponse later = add(List.of(chapter("2", "Two", "2"), chapter("5", "Five", "5"),
                chapter("4", "Four", "4")));

        assertThat(published.stream(ChaptersReportedEvent.class)).singleElement().satisfies(event -> {
            assertThat(event.editionId()).isEqualTo(later.editionId());
            assertThat(event.novelId()).isEqualTo(later.novelId());
            assertThat(event.reporterId()).isEqualTo(reporterId);
            assertThat(event.numbers()).usingElementComparator(SheetChapterServiceTest::compareNumbers)
                    .containsExactly(new BigDecimal("4"), new BigDecimal("5"));
            assertThat(event.firstChapterId()).isEqualTo(later.chapters().get(2).id());
        });
    }

    @Test
    void announcesNothingForTheFirstChaptersOfAnEditionNorForAMissingOneBelowTheLatest() {
        add(List.of(chapter("1", "One", "1"), chapter("3", "Three", "3")));
        add(List.of(chapter("2", "Two", "2")));

        assertThat(published.stream(ChaptersReportedEvent.class)).isEmpty();
    }

    @Test
    void announcesNothingForAReportThatFillsTheListPastTwentyNewChapters() {
        add(List.of(chapter("0", "Zero", "0")));

        add(IntStream.rangeClosed(1, SheetChapterService.MAX_NEWS + 1)
                .mapToObj(number -> chapter(String.valueOf(number), "Chapter", String.valueOf(number)))
                .toList());

        assertThat(published.stream(ChaptersReportedEvent.class)).isEmpty();
    }

    @Test
    void recordsWhatTheReportShowedOfTheEditionAndTrustsTheCheckOnceASecondMemberMadeOne() {
        SheetReportResponse report = add(List.of(chapter("1", "One", "1"), chapter("2", "Two", "2")));

        EditionResponse edition = editions.requireEdition(report.editionId());

        assertThat(edition.chapterCount()).isEqualTo(2);
        assertThat(edition.lastCheckedAt()).isNull();

        add(List.of(), SheetServiceTest.member(entities, "nadia"));

        assertThat(editions.requireEdition(report.editionId()).lastCheckedAt()).isNotNull();
    }

    private SheetReportResponse add(List<SheetChapterRequest> chapters) {
        return add(chapters, reporterId);
    }

    private SheetReportResponse add(List<SheetChapterRequest> chapters, long memberId) {
        SheetReportRequest report = report(chapters);
        SheetReportResponse added =
                sheetChapters.add(sheetEditions.editionOf(report, memberId), report.chapters(), memberId);
        entities.flush();
        entities.clear();

        return added;
    }

    private Object single(String sql, Object id) {
        entities.flush();

        return entities.getEntityManager().createNativeQuery(sql).setParameter("id", id).getSingleResult();
    }

    private List<Object> column(String sql, Object id) {
        entities.flush();
        List<?> values = entities.getEntityManager().createNativeQuery(sql).setParameter("id", id).getResultList();

        return List.copyOf(values);
    }

    private List<Object> row(String sql, Object id) {
        Object[] values = (Object[]) single(sql, id);

        return Arrays.stream(values)
                .map(value -> value instanceof Number number && !(value instanceof BigDecimal)
                        ? (Object) number.longValue() : value)
                .toList();
    }

    /** An edition the ingestion stored, with the text of its chapters and no address. */
    private EditionResponse ingested(List<Integer> numbers) {
        Long novelId = catalog.createReported(
                new ReportedNovelRequest("Saga", "Author", "", null, null, List.of()), "saga");
        EditionResponse edition = editions.recordSourceEdition(novelId, new SourceAddress(SOURCE, ADDRESS, "fr"));

        for (int number : numbers) {
            entities.getEntityManager().createNativeQuery("""
                    INSERT INTO chapters (novel_id, edition_id, chapter_number, title, content, created_at, updated_at)
                    VALUES (:novel, :edition, :number, 'Chapter', 'Text of ' || :number, now(), now())
                    """)
                    .setParameter("novel", novelId)
                    .setParameter("edition", edition.id())
                    .setParameter("number", number)
                    .executeUpdate();
        }

        return edition;
    }

    private static int compareNumbers(BigDecimal first, BigDecimal second) {
        return first == null || second == null ? Boolean.compare(first == null, second == null)
                : first.compareTo(second);
    }
}
