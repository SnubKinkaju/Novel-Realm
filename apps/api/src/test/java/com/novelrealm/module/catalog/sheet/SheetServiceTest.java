package com.novelrealm.module.catalog.sheet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.account.throttle.AttemptThrottleService;
import com.novelrealm.module.account.throttle.TooManyAttemptsException;
import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.catalog.chapter.ChapterIndexService;
import com.novelrealm.module.catalog.edition.EditionChapterService;
import com.novelrealm.module.catalog.edition.EditionService;
import com.novelrealm.module.catalog.extension.ExtensionIndexService;
import com.novelrealm.module.catalog.extension.ExtensionSiteResponse;
import com.novelrealm.module.catalog.genre.GenreEntity;
import com.novelrealm.module.catalog.merge.WorkMergeLogService;
import com.novelrealm.module.catalog.novel.CatalogImportService;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.novel.NovelStatus;
import com.novelrealm.module.catalog.sheet.SheetReportRequest.SheetChapterRequest;
import com.novelrealm.module.catalog.sheet.SheetReportResponse.ReportedChapterResponse;
import com.novelrealm.platform.web.ApiException;

@DataJpaTest
@Import({PostgresContainerConfiguration.class, SheetService.class, SheetValidator.class, SheetEditionService.class,
        SheetChapterService.class, EditionService.class, EditionChapterService.class, CatalogImportService.class,
        ChapterCatalogService.class, ChapterIndexService.class, WorkMergeLogService.class, NovelCatalogService.class})
class SheetServiceTest {

    static final String EMAIL = "reader@example.com";
    static final String SOURCE = "romans";
    static final String ADDRESS = "/roman/saga";

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private SheetService sheets;

    @MockitoBean
    private UserDirectoryService directory;

    @MockitoBean
    private AttemptThrottleService throttle;

    @MockitoBean
    private ExtensionIndexService extensionIndex;

    private long reporterId;

    @BeforeEach
    void signIn() {
        reporterId = member(entities, "reader");
        when(directory.requireIdByEmail(EMAIL)).thenReturn(reporterId);
        when(extensionIndex.requireSite(SOURCE)).thenReturn(
                new ExtensionSiteResponse(SOURCE, "fr", Set.of("www.romans.example")));
    }

    @Test
    void createsTheWorkAndItsEditionOnTheFirstReportOfAPage() {
        entities.persist(new GenreEntity("Fantasy"));
        entities.persist(new GenreEntity("Drama"));
        SheetReportRequest report = new SheetReportRequest(SOURCE, "https://www.romans.example/roman/saga", "fr",
                "Saga", "Author", "A long road", "https://img.example/saga.jpg", NovelStatus.COMPLETED,
                List.of("Fantasy", "fantasy", " DRAMA ", "Buy cheap watches"), List.of(chapter("1", "Opening", "1")));

        SheetReportResponse created = sheets.report(EMAIL, report);

        assertThat(created.created()).isTrue();
        assertThat(created.added()).isEqualTo(1);
        assertThat(row("SELECT slug, title, author, description, cover_image_url, status, source FROM novels "
                + "WHERE id = :id", created.novelId())).containsExactly(
                        "saga-romans", "Saga", "Author", "A long road", "https://img.example/saga.jpg", "COMPLETED",
                        null);
        assertThat(column("SELECT g.name FROM genres g JOIN novel_genre ng ON ng.genre_id = g.id "
                + "WHERE ng.novel_id = :id ORDER BY g.name", created.novelId())).containsExactly("Drama", "Fantasy");
        assertThat(single("SELECT count(*) FROM genres WHERE name ILIKE :id", "buy%")).isEqualTo(0L);
        assertThat(row("SELECT novel_id, source, address, language, reported_by, chapter_count FROM novel_editions "
                + "WHERE id = :id", created.editionId())).containsExactly(
                        created.novelId(), SOURCE, ADDRESS, "fr", reporterId, 1L);
        assertThat(row("SELECT title, content, address FROM chapters WHERE edition_id = :id", created.editionId()))
                .containsExactly("Opening", "", "/roman/saga/1");
    }

    @Test
    void reportingThePageAgainAddsNothingAndAnswersTheSameChapters() {
        SheetReportRequest report = report(List.of(chapter("1", "Opening", "1"), chapter("2", "Road", "2")));
        SheetReportResponse first = sheets.report(EMAIL, report);

        SheetReportResponse again = sheets.report(EMAIL, report);

        assertThat(again.created()).isFalse();
        assertThat(again.added()).isZero();
        assertThat(again.novelId()).isEqualTo(first.novelId());
        assertThat(again.editionId()).isEqualTo(first.editionId());
        assertThat(again.chapters()).isEqualTo(first.chapters());
    }

    @Test
    void theFirstWriterOfAnAddressWinsWithinAReportAndAcrossReports() {
        SheetReportResponse first = sheets.report(EMAIL,
                report(List.of(chapter("1", "Opening", "1"), chapter("1", "Duplicate", "7"))));

        SheetReportResponse later = sheets.report(EMAIL, report(List.of(chapter("1", "Renamed", "9"))));

        assertThat(first.chapters()).singleElement().satisfies(chapter -> {
            assertThat(chapter.sourceNumber()).isEqualByComparingTo("1");
            assertThat(later.chapters()).containsExactly(chapter);
        });

        assertThat(column("SELECT title FROM chapters WHERE edition_id = :id", first.editionId()))
                .containsExactly("Opening");
    }

    @Test
    void writesTheFieldsOfASheetAgainOnlyOnceSixHoursPassed() {
        SheetReportResponse first = sheets.report(EMAIL, report(List.of()));
        sheets.report(EMAIL, retitled("Saga, renamed"));

        assertThat(single("SELECT title FROM novels WHERE id = :id", first.novelId())).isEqualTo("Saga");

        reportedAgo(first.editionId(), SheetEditionService.FIELDS_REFRESH.plus(Duration.ofMinutes(1)));
        sheets.report(EMAIL, retitled("Saga, renamed"));

        assertThat(single("SELECT title FROM novels WHERE id = :id", first.novelId())).isEqualTo("Saga, renamed");
        assertThat(single("SELECT description FROM novels WHERE id = :id", first.novelId())).isEqualTo("Kept");
    }

    @Test
    void aMemberWhoDidNotCreateTheSheetRewritesItsFieldsOnlyOnceASecondMemberReportsTheSameChange() {
        SheetReportResponse first = sheets.report(EMAIL, report(List.of()));
        reportedAgo(first.editionId(), SheetEditionService.FIELDS_REFRESH.plus(Duration.ofMinutes(1)));
        String mallory = otherMember("mallory");
        String nadia = otherMember("nadia");

        sheets.report(mallory, retitled("Slur"));
        sheets.report(nadia, retitled("Saga, renamed"));
        sheets.report(nadia, retitled("Saga, renamed"));

        assertThat(single("SELECT title FROM novels WHERE id = :id", first.novelId())).isEqualTo("Saga");

        sheets.report(mallory, retitled("Saga, renamed"));

        assertThat(single("SELECT title FROM novels WHERE id = :id", first.novelId())).isEqualTo("Saga, renamed");
        assertThat(single("SELECT pending_sheet_change FROM novel_editions WHERE id = :id", first.editionId()))
                .isNull();
    }

    @Test
    void refusesTheWorkAReportWouldCreatePastTheLimitOfTheMemberButNotAReportOfAKnownPage() {
        sheets.report(EMAIL, report(List.of(chapter("1", "Opening", "1"))));
        doThrow(new TooManyAttemptsException(Duration.ofMinutes(20)))
                .when(throttle).requireSheetCreationAllowed(anyLong());
        SheetReportRequest unknownPage = new SheetReportRequest(SOURCE, "/roman/autre", "fr", "Autre", null, null,
                null, null, null, List.of());

        SheetReportResponse known = sheets.report(EMAIL, report(List.of(chapter("2", "Road", "2"))));

        assertThat(known.added()).isEqualTo(1);
        assertThatThrownBy(() -> sheets.report(EMAIL, unknownPage)).isInstanceOf(TooManyAttemptsException.class);
        assertThat(single("SELECT count(*) FROM novel_editions WHERE address = :id", "/roman/autre")).isEqualTo(0L);
    }

    @Test
    void countsTheChaptersAReportAddsAgainstTheLimitOfItsMember() {
        sheets.report(EMAIL, report(List.of(chapter("1", "Opening", "1"))));
        doThrow(new TooManyAttemptsException(Duration.ofMinutes(20)))
                .when(throttle).requireSheetChaptersAllowed(anyLong(), eq(2));

        SheetReportResponse again = sheets.report(EMAIL, report(List.of(chapter("1", "Opening", "1"))));

        assertThat(again.added()).isZero();
        assertThatThrownBy(() -> sheets.report(EMAIL, report(List.of(chapter("2", "Two", "2"),
                chapter("3", "Three", "3"))))).isInstanceOf(TooManyAttemptsException.class);
        verify(throttle).requireSheetChaptersAllowed(reporterId, 1);
    }

    @Test
    void refusesAReportPastTheLimitOfTheMemberBeforeStoringAnything() {
        doThrow(new TooManyAttemptsException(Duration.ofMinutes(20)))
                .when(throttle).requireSheetReportAllowed(anyLong());

        assertThatThrownBy(() -> sheets.report(EMAIL, report(List.of(chapter("1", "Opening", "1")))))
                .isInstanceOf(TooManyAttemptsException.class);
        assertThat(single("SELECT count(*) FROM novel_editions WHERE source = :id", SOURCE)).isEqualTo(0L);
    }

    @Test
    void refusesAReportThatWouldFillTheEditionPastItsLimit() {
        SheetReportResponse first = sheets.report(EMAIL, report(List.of(chapter("0", "Prologue", "0"))));
        entities.getEntityManager().createNativeQuery("""
                INSERT INTO chapters (novel_id, edition_id, chapter_number, title, content, address, created_at,
                                      updated_at)
                SELECT :novel, :edition, n, '', '', '/roman/saga/' || n, now(), now()
                FROM generate_series(2, :last) AS n
                """)
                .setParameter("novel", first.novelId())
                .setParameter("edition", first.editionId())
                .setParameter("last", SheetChapterService.MAX_CHAPTERS_PER_EDITION - 1)
                .executeUpdate();

        SheetReportRequest overflowing = report(List.of(chapter("a", "A", null), chapter("b", "B", null)));

        assertThatThrownBy(() -> sheets.report(EMAIL, overflowing)).isInstanceOfSatisfying(ApiException.class,
                refused -> assertThat(refused.code().name()).isEqualTo("EDITION_FULL"));
    }

    @Test
    void theChaptersAnotherMemberAloneAddedLeaveTheRoomOfTheEdition() {
        SheetReportResponse first = sheets.report(EMAIL, report(List.of(chapter("0", "Prologue", "0"))));
        long mallory = member(entities, "mallory");
        fill(first, 2, SheetChapterService.MAX_CHAPTERS_PER_EDITION - 2, null);
        fill(first, SheetChapterService.MAX_CHAPTERS_PER_EDITION,
                SheetChapterService.MAX_CHAPTERS_PER_EDITION + SheetChapterService.MAX_UNCONFIRMED_PER_MEMBER - 1,
                mallory);

        SheetReportResponse later = sheets.report(EMAIL, report(List.of(chapter("a", "A", null))));

        assertThat(later.added()).isEqualTo(1);
    }

    @Test
    void refusesAMemberWhoAddsMoreThanTheirShareToAnEditionAnotherMemberCreated() {
        SheetReportResponse first = sheets.report(EMAIL, report(List.of(chapter("0", "Prologue", "0"))));
        String mallory = otherMember("mallory");
        fill(first, 2, SheetChapterService.MAX_UNCONFIRMED_PER_MEMBER + 1, directory.requireIdByEmail(mallory));

        SheetReportRequest more = report(List.of(chapter("a", "A", null)));

        assertThatThrownBy(() -> sheets.report(mallory, more)).isInstanceOfSatisfying(ApiException.class,
                refused -> assertThat(refused.code().name()).isEqualTo("EDITION_FULL"));
        assertThat(sheets.report(EMAIL, more).added()).isEqualTo(1);
    }

    @Test
    void answersEachChapterOfTheReportUnderItsServerIdNumberedInTheOrderOfTheReport() {
        SheetReportResponse report = sheets.report(EMAIL, report(List.of(chapter("2", "Two", "2"),
                chapter("1", "One", "1"))));

        assertThat(report.chapters()).extracting(ReportedChapterResponse::address)
                .containsExactly("/roman/saga/2", "/roman/saga/1");
        assertThat(report.chapters()).extracting(ReportedChapterResponse::chapterNumber).containsExactly(1, 2);
        assertThat(single("SELECT address FROM chapters WHERE id = :id", report.chapters().getFirst().id()))
                .isEqualTo("/roman/saga/2");
    }

    static SheetReportRequest report(List<SheetChapterRequest> chapters) {
        return new SheetReportRequest(SOURCE, ADDRESS, "fr", "Saga", "Author", "Kept", null, null, null, chapters);
    }

    static SheetChapterRequest chapter(String slug, String name, @Nullable String number) {
        return new SheetChapterRequest(ADDRESS + "/" + slug, name, number == null ? null : new BigDecimal(number),
                Instant.parse("2026-12-01T08:00:00Z"));
    }

    static long member(TestEntityManager entities, String pseudo) {
        return ((Number) entities.getEntityManager()
                .createNativeQuery("""
                        INSERT INTO users (pseudo, email, provider, created_at, updated_at)
                        VALUES (:pseudo, :email, 'LOCAL', now(), now()) RETURNING id
                        """)
                .setParameter("pseudo", pseudo)
                .setParameter("email", pseudo + "@example.com")
                .getSingleResult()).longValue();
    }

    /** Another member, signed in under the email this answers. */
    private String otherMember(String pseudo) {
        long id = member(entities, pseudo);
        String email = pseudo + "@example.com";
        when(directory.requireIdByEmail(email)).thenReturn(id);

        return email;
    }

    /** Chapters of the ordinals from {@code first} to {@code last}, which another member alone vouches for if any. */
    private void fill(SheetReportResponse edition, int first, int last, @Nullable Long unconfirmedBy) {
        entities.getEntityManager().createNativeQuery("""
                INSERT INTO chapters (novel_id, edition_id, chapter_number, title, content, address, unconfirmed_by,
                                      created_at, updated_at)
                SELECT :novel, :edition, n, '', '', '/roman/saga/' || n, NULLIF(:member, 0), now(), now()
                FROM generate_series(:first, :last) AS n
                """)
                .setParameter("novel", edition.novelId())
                .setParameter("edition", edition.editionId())
                .setParameter("member", unconfirmedBy == null ? 0L : unconfirmedBy)
                .setParameter("first", first)
                .setParameter("last", last)
                .executeUpdate();
    }

    private SheetReportRequest retitled(String title) {
        return new SheetReportRequest(SOURCE, ADDRESS, "fr", title, "Author", "", null, null, null, List.of());
    }

    private void reportedAgo(long editionId, Duration age) {
        entities.getEntityManager()
                .createNativeQuery("UPDATE novel_editions SET last_reported_at = now() - make_interval(secs => :age) "
                        + "WHERE id = :id")
                .setParameter("age", age.toSeconds())
                .setParameter("id", editionId)
                .executeUpdate();
        entities.clear();
    }

    private Object single(String sql, Object id) {
        entities.flush();

        return entities.getEntityManager().createNativeQuery(sql).setParameter("id", id).getSingleResult();
    }

    private List<Object> column(String sql, Object id) {
        entities.flush();
        List<?> values = entities.getEntityManager().createNativeQuery(sql).setParameter("id", id).getResultList();

        return new ArrayList<>(values);
    }

    private List<Object> row(String sql, Object id) {
        Object[] values = (Object[]) single(sql, id);

        return Arrays.stream(values).map(SheetServiceTest::plain).toList();
    }

    private static Object plain(Object value) {
        return value instanceof Number number && !(value instanceof BigDecimal) ? number.longValue() : value;
    }
}
