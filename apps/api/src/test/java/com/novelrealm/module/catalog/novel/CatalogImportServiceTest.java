package com.novelrealm.module.catalog.novel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.catalog.chapter.ChapterIndexService;
import com.novelrealm.module.catalog.chapter.ChapterImportRequest;
import com.novelrealm.module.catalog.chapter.ChapterResponse;
import com.novelrealm.module.catalog.edition.EditionResponse;
import com.novelrealm.module.catalog.edition.EditionService;
import com.novelrealm.module.catalog.edition.SourceFreshnessProjection;
import com.novelrealm.module.catalog.genre.GenreEntity;
import com.novelrealm.module.catalog.merge.WorkMergeLogService;

@DataJpaTest
@Import({PostgresContainerConfiguration.class, CatalogImportService.class, ChapterCatalogService.class,
        ChapterIndexService.class, EditionService.class, WorkMergeLogService.class})
class CatalogImportServiceTest {

    private static final String SOURCE = "chikari";
    private static final SourceFreshnessProjection FRESHNESS =
            new SourceFreshnessProjection(12, new BigDecimal("12"), Instant.parse("2026-11-02T08:00:00Z"));

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private CatalogImportService imports;

    @Autowired
    private EditionService editions;

    @Autowired
    private ChapterCatalogService chapters;

    @Test
    void createsANovelOfTheSourceWithItsGenresReusingTheKnownOnes() {
        GenreEntity fantasy = entities.persist(new GenreEntity("Fantasy"));

        NovelImportResponse imported = imports.upsert(novelImport(7, "saga", "Author", List.of("Fantasy", "Romance")));

        NovelEntity stored = stored(imported.id());
        assertThat(imported.created()).isTrue();
        assertThat(stored.getSlug()).isEqualTo("saga");
        assertThat(stored.getSource()).isEqualTo(SOURCE);
        assertThat(stored.getSourceId()).isEqualTo(7);
        assertThat(stored.getFreshness().sameAs(FRESHNESS)).isTrue();
        assertThat(stored.getLastSyncedAt()).isNull();
        assertThat(stored.getGenres()).extracting(GenreEntity::getName).containsExactlyInAnyOrder("Fantasy", "Romance");
        assertThat(stored.getGenres()).extracting(GenreEntity::getId).contains(fantasy.getId());
        assertThat(editions.editionsOf(imported.id())).singleElement().satisfies(edition -> {
            assertThat(edition.source()).isEqualTo(SOURCE);
            assertThat(edition.address()).isEqualTo("/novels/saga");
            assertThat(edition.language()).isEqualTo(CatalogImportService.IMPORTED_LANGUAGE);
            assertThat(edition.chapterCount()).isEqualTo(FRESHNESS.chapterCount());
            assertThat(edition.lastCheckedAt()).isNull();
        });
    }

    @Test
    void aReportedSheetTakesTheGenresOfTheCatalogueWhateverTheirCaseAndAddsNone() {
        GenreEntity fantasy = entities.persist(new GenreEntity("Fantasy"));
        long genres = genreCount();

        Long novelId = imports.createReported(new ReportedNovelRequest("Saga", "Author", "", null, null,
                List.of("fantasy", " FANTASY ", "Buy cheap watches")), "saga");

        assertThat(stored(novelId).getGenres()).extracting(GenreEntity::getId).containsExactly(fantasy.getId());
        assertThat(genreCount()).isEqualTo(genres);
    }

    @Test
    void aReportedSheetThatNamesNoKnownGenreKeepsThoseOfTheWork() {
        GenreEntity fantasy = entities.persist(new GenreEntity("Fantasy"));
        Long novelId = imports.createReported(
                new ReportedNovelRequest("Saga", "Author", "", null, null, List.of("Fantasy")), "saga");

        imports.refreshReported(novelId, new ReportedNovelRequest("Saga", "", "", null, null, List.of("Unknown")));

        assertThat(stored(novelId).getGenres()).extracting(GenreEntity::getId).containsExactly(fantasy.getId());
    }

    @Test
    void namesTheChangeAReportedSheetWouldMakeTheSameForTwoReportsOfTheSameFields() {
        entities.persist(new GenreEntity("Fantasy"));
        ReportedNovelRequest sheet = new ReportedNovelRequest("Saga", "Author", "A road", null, NovelStatus.ONGOING,
                List.of("Fantasy"));
        Long novelId = imports.createReported(sheet, "saga");
        ReportedNovelRequest renamed = new ReportedNovelRequest("Saga, renamed", "", "", null, null, List.of());

        assertThat(imports.reportedChange(novelId, sheet)).isEmpty();
        assertThat(imports.reportedChange(novelId, new ReportedNovelRequest("Saga", "", "", null, null,
                List.of("FANTASY", "Unknown")))).isEmpty();
        assertThat(imports.reportedChange(novelId, renamed)).hasValueSatisfying(change -> {
            assertThat(change).hasSize(64);
            assertThat(imports.reportedChange(novelId, renamed)).contains(change);
            assertThat(imports.reportedChange(novelId, new ReportedNovelRequest("Saga, renamed", "Author", "A road",
                    null, NovelStatus.ONGOING, List.of("Fantasy")))).contains(change);
        });

        assertThat(imports.reportedChange(novelId, new ReportedNovelRequest("Saga", "", "", null,
                NovelStatus.COMPLETED, List.of()))).isNotEqualTo(imports.reportedChange(novelId, renamed));
    }

    @Test
    void updatesTheNovelOfTheSameSourceIdentityKeepingAnAuthorTheSourceLost() {
        Long novelId = imports.upsert(novelImport(7, "saga", "Author", List.of())).id();

        NovelImportResponse again = imports.upsert(novelImport(7, "saga", " ", List.of()));

        assertThat(again).isEqualTo(new NovelImportResponse(novelId, false));
        assertThat(stored(novelId).getAuthor()).isEqualTo("Author");
        assertThat(editions.editionsOf(novelId)).hasSize(1);
    }

    @Test
    void adoptsANovelOfTheSameSlugThatPredatesTheSourceWithItsEdition() {
        NovelEntity legacy =
                entities.persistAndFlush(new NovelEntity("saga", "Old title", "Author", NovelStatus.ONGOING));
        long legacyEdition = legacyEdition(legacy.getId(), "saga");

        NovelImportResponse imported = imports.upsert(novelImport(7, "saga", "Author", List.of()));

        assertThat(imported).isEqualTo(new NovelImportResponse(legacy.getId(), true));
        assertThat(stored(legacy.getId()).getSource()).isEqualTo(SOURCE);
        assertThat(stored(legacy.getId()).getTitle()).isEqualTo("Title saga");
        assertThat(editions.editionsOf(legacy.getId())).singleElement().satisfies(edition -> {
            assertThat(edition.id()).isEqualTo(legacyEdition);
            assertThat(edition.source()).isEqualTo(SOURCE);
            assertThat(edition.address()).isEqualTo("/novels/saga");
        });
    }

    @Test
    void adoptsTheWorkAMemberReportedAtTheAddressOfTheNovelWithItsEdition() {
        NovelEntity reported =
                entities.persistAndFlush(new NovelEntity("saga-chikari", "Saga", "Author", NovelStatus.ONGOING));
        long reportedEdition = edition(reported.getId(), SOURCE, "/novels/saga");

        NovelImportResponse imported = imports.upsert(novelImport(7, "saga", "Author", List.of()));

        assertThat(imported).isEqualTo(new NovelImportResponse(reported.getId(), true));
        assertThat(stored(reported.getId()).getSourceId()).isEqualTo(7);
        assertThat(editions.editionsOf(reported.getId())).extracting(EditionResponse::id)
                .containsExactly(reportedEdition);
        assertThat(imports.addChapter(new ChapterImportRequest(reported.getId(), 1, BigDecimal.ONE,
                "/novels/saga/1", "Opening", "Text"))).isTrue();
        assertThat(chapters.chaptersOfNovel(reported.getId())).extracting(ChapterResponse::editionId)
                .containsExactly(reportedEdition);
    }

    @Test
    void anAdoptedWorkWhoseChaptersReportsStoredLeavesTheirEditionToTheReports() {
        NovelEntity reported =
                entities.persistAndFlush(new NovelEntity("saga-chikari", "Saga", "Author", NovelStatus.ONGOING));
        long reportedEdition = edition(reported.getId(), SOURCE, "/novels/saga");
        reportedChapter(reported.getId(), reportedEdition);

        Long novelId = imports.upsert(novelImport(7, "saga", "Author", List.of())).id();
        imports.recordSync(novelId, FRESHNESS);
        imports.markChecked(novelId);
        EditionResponse edition = sourceEdition(novelId);

        assertThat(novelId).isEqualTo(reported.getId());
        assertThat(imports.chaptersFromReports(novelId)).isTrue();
        assertThat(edition.chapterCount()).isNull();
        assertThat(edition.lastCheckedAt()).isNull();
        assertThat(stored(novelId).getFreshness().sameAs(FRESHNESS)).isTrue();
        assertThat(imports.ingestedParts(edition)).isEqualTo(new CatalogImportService.IngestedParts(true, false));
    }

    @Test
    void theIngestionKeepsTheFieldsAndTheChaptersOfTheEditionOfAWorkItStoredAlone() {
        Long novelId = imports.upsert(novelImport(7, "saga", "Author", List.of())).id();
        imports.addChapter(new ChapterImportRequest(novelId, 1, BigDecimal.ONE, "/novels/saga/1", "Opening", "Text"));
        NovelEntity reported =
                entities.persistAndFlush(new NovelEntity("tale-chikari", "Tale", "Author", NovelStatus.ONGOING));
        long reportedEdition = edition(reported.getId(), SOURCE, "/novels/tale");

        assertThat(imports.chaptersFromReports(novelId)).isFalse();
        assertThat(imports.ingestedParts(sourceEdition(novelId)))
                .isEqualTo(new CatalogImportService.IngestedParts(true, true));
        assertThat(imports.ingestedParts(editions.requireEdition(reportedEdition)))
                .isEqualTo(new CatalogImportService.IngestedParts(false, false));
    }

    @Test
    void suffixesASlugThatAnotherSourceHolds() {
        NovelEntity other = new NovelEntity("saga", "Other", "Author", NovelStatus.ONGOING);
        other.attachSource("elsewhere", 1, "saga");
        entities.persistAndFlush(other);
        NovelEntity suffixed = new NovelEntity("saga-chikari", "Other", "Author", NovelStatus.ONGOING);
        suffixed.attachSource("elsewhere", 2, "saga-chikari");
        entities.persistAndFlush(suffixed);

        NovelImportResponse imported = imports.upsert(novelImport(7, "saga", "Author", List.of()));

        assertThat(stored(imported.id()).getSlug()).isEqualTo("saga-chikari-2");
    }

    @Test
    void knowsTheImportedNovelsButNeverOneWithoutSourceId() {
        imports.upsert(novelImport(7, "saga", "Author", List.of()));

        assertThat(imports.isImported(SOURCE, 7)).isTrue();
        assertThat(imports.isImported(SOURCE, 8)).isFalse();
        assertThat(imports.isImported(SOURCE, NovelImportRequest.NO_SOURCE_ID)).isFalse();
    }

    @Test
    void listsTheNovelsOfTheSourceByTheirSourceSlug() {
        Long novelId = imports.upsert(novelImport(7, "saga", "Author", List.of())).id();
        imports.markChecked(novelId);

        List<SourcedNovelResponse> novels = imports.novelsOfSource(SOURCE);

        assertThat(novels).singleElement().satisfies(novel -> {
            assertThat(novel.slug()).isEqualTo("saga");
            assertThat(novel.freshness().sameAs(FRESHNESS)).isTrue();
        });

        assertThat(stored(novelId).getLastSyncedAt()).isNotNull();
        assertThat(sourceEdition(novelId).lastCheckedAt()).isNotNull();
    }

    @Test
    void refreshesTheFieldsAndRecordsTheSync() {
        Long novelId = imports.upsert(novelImport(7, "saga", "Author", List.of())).id();
        SourceFreshnessProjection moved =
                new SourceFreshnessProjection(13, new BigDecimal("13"), Instant.parse("2026-11-03T08:00:00Z"));
        NovelImportRequest completed = new NovelImportRequest(SOURCE, 7, "saga", "/novels/saga", "Saga", "Author",
                "Now over", null, NovelStatus.COMPLETED, false, List.of(), moved);

        imports.refresh(novelId, completed);

        NovelEntity stored = stored(novelId);
        assertThat(stored.getStatus()).isEqualTo(NovelStatus.COMPLETED);
        assertThat(stored.getDescription()).isEqualTo("Now over");
        assertThat(stored.getFreshness().sameAs(moved)).isTrue();
        assertThat(stored.getLastSyncedAt()).isNotNull();
        assertThat(sourceEdition(novelId).chapterCount()).isEqualTo(moved.chapterCount());
        assertThat(sourceEdition(novelId).lastCheckedAt()).isNotNull();
    }

    @Test
    void storesAChapterOnceInTheEditionOfTheSourceAndReportsItsNumbers() {
        Long novelId = imports.upsert(novelImport(7, "saga", "Author", List.of())).id();
        ChapterImportRequest first =
                new ChapterImportRequest(novelId, 1, new BigDecimal("1.00"), "/novels/saga/1", "Opening", "Text");

        assertThat(imports.addChapter(first)).isTrue();
        assertThat(chapters.chaptersOfNovel(novelId)).singleElement().satisfies(chapter -> {
            assertThat(chapter.editionId()).isEqualTo(sourceEdition(novelId).id());
            assertThat(chapter.address()).isEqualTo("/novels/saga/1");
        });

        assertThat(imports.chapterNumbers(novelId)).containsExactly(1);
        assertThat(imports.highestChapterNumber(novelId)).isEqualTo(1);
        assertThat(imports.hasChapter(novelId, 1)).isTrue();

        assertThat(imports.addChapter(first)).isFalse();
    }

    @Test
    void theNumbersOfTheSourceLeaveThoseOfAnotherEditionAMergeBroughtIn() {
        Long novelId = imports.upsert(novelImport(7, "saga", "Author", List.of())).id();
        imports.addChapter(new ChapterImportRequest(novelId, 1, BigDecimal.ONE, null, "Opening", "Text"));
        entities.getEntityManager().createNativeQuery("""
                        WITH merged AS (
                            INSERT INTO novel_editions (novel_id, source, address, language, merged_at)
                            VALUES (:novelId, 'other', 'saga', 'en', now()) RETURNING id)
                        INSERT INTO chapters (novel_id, edition_id, chapter_number, title, content, created_at, updated_at)
                        SELECT :novelId, merged.id, number, 'Other ' || number, 'Text', now(), now()
                        FROM merged, generate_series(1, 3) AS number
                        """)
                .setParameter("novelId", novelId)
                .executeUpdate();

        assertThat(imports.chapterNumbers(novelId)).containsExactly(1);
        assertThat(imports.highestChapterNumber(novelId)).isEqualTo(1);
        assertThat(imports.hasChapter(novelId, 2)).isFalse();
        assertThat(imports.addChapter(new ChapterImportRequest(novelId, 2, BigDecimal.TWO, null, "Bridge", "Text")))
                .isTrue();
    }

    @Test
    void refusesAChapterOfAnUnknownNovel() {
        ChapterImportRequest orphan = new ChapterImportRequest(-1L, 1, BigDecimal.ONE, null, "Opening", "Text");

        assertThatThrownBy(() -> imports.addChapter(orphan)).isInstanceOf(NovelNotFoundException.class);
    }

    @Test
    void recordsTheSyncOfANovel() {
        Long novelId = imports.upsert(novelImport(7, "saga", "Author", List.of())).id();
        SourceFreshnessProjection moved =
                new SourceFreshnessProjection(14, new BigDecimal("14"), Instant.parse("2026-11-04T08:00:00Z"));

        imports.recordSync(novelId, moved);

        assertThat(stored(novelId).getFreshness().sameAs(moved)).isTrue();
        assertThat(stored(novelId).getLastSyncedAt()).isNotNull();
        assertThat(sourceEdition(novelId).chapterCount()).isEqualTo(moved.chapterCount());
        assertThat(sourceEdition(novelId).lastCheckedAt()).isNotNull();
    }

    private NovelEntity stored(Long novelId) {
        entities.flush();
        entities.clear();

        return entities.getEntityManager()
                .createQuery("select n from NovelEntity n left join fetch n.genres where n.id = :id", NovelEntity.class)
                .setParameter("id", novelId)
                .getSingleResult();
    }

    private long genreCount() {
        entities.flush();

        return ((Number) entities.getEntityManager().createNativeQuery("SELECT count(*) FROM genres")
                .getSingleResult()).longValue();
    }

    private EditionResponse sourceEdition(Long novelId) {
        entities.flush();

        return editions.requireEditionAt(novelId, SOURCE);
    }

    /** A chapter a member's report stored in the edition, without its text. */
    private void reportedChapter(Long novelId, long editionId) {
        entities.getEntityManager().createNativeQuery("""
                        INSERT INTO chapters (novel_id, edition_id, chapter_number, title, content, source_number,
                                              address, created_at, updated_at)
                        VALUES (:novelId, :editionId, 1, 'Opening', '', 1, '/novels/saga/1', now(), now())
                        """)
                .setParameter("novelId", novelId)
                .setParameter("editionId", editionId)
                .executeUpdate();
    }

    /** The edition the migration of the works gave a novel stored before the catalogue had a source. */
    private long legacyEdition(Long novelId, String slug) {
        return edition(novelId, EditionService.LEGACY_SOURCE, slug);
    }

    private long edition(Long novelId, String source, String address) {
        return ((Number) entities.getEntityManager().createNativeQuery("""
                        INSERT INTO novel_editions (novel_id, source, address, language)
                        VALUES (:novel, :source, :address, 'en') RETURNING id
                        """)
                .setParameter("novel", novelId)
                .setParameter("source", source)
                .setParameter("address", address)
                .getSingleResult()).longValue();
    }

    private static NovelImportRequest novelImport(long sourceId, String slug, String author, List<String> genres) {
        return new NovelImportRequest(SOURCE, sourceId, slug, "/novels/" + slug, "Title " + slug, author,
                "Description", null, NovelStatus.ONGOING, false, genres, FRESHNESS);
    }
}
