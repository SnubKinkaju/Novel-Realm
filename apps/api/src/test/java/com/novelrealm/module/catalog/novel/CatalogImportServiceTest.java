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
import com.novelrealm.module.catalog.genre.GenreEntity;

@DataJpaTest
@Import({PostgresContainerConfiguration.class, CatalogImportService.class, ChapterCatalogService.class,
        ChapterIndexService.class})
class CatalogImportServiceTest {

    private static final String SOURCE = "chikari";
    private static final SourceFreshnessProjection FRESHNESS =
            new SourceFreshnessProjection(12, new BigDecimal("12"), Instant.parse("2026-11-02T08:00:00Z"));

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private CatalogImportService imports;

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
    }

    @Test
    void updatesTheNovelOfTheSameSourceIdentityKeepingAnAuthorTheSourceLost() {
        Long novelId = imports.upsert(novelImport(7, "saga", "Author", List.of())).id();

        NovelImportResponse again = imports.upsert(novelImport(7, "saga", " ", List.of()));

        assertThat(again).isEqualTo(new NovelImportResponse(novelId, false));
        assertThat(stored(novelId).getAuthor()).isEqualTo("Author");
    }

    @Test
    void adoptsANovelOfTheSameSlugThatPredatesTheSource() {
        NovelEntity legacy =
                entities.persistAndFlush(new NovelEntity("saga", "Old title", "Author", NovelStatus.ONGOING));

        NovelImportResponse imported = imports.upsert(novelImport(7, "saga", "Author", List.of()));

        assertThat(imported).isEqualTo(new NovelImportResponse(legacy.getId(), true));
        assertThat(stored(legacy.getId()).getSource()).isEqualTo(SOURCE);
        assertThat(stored(legacy.getId()).getTitle()).isEqualTo("Title saga");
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
    }

    @Test
    void refreshesTheFieldsAndRecordsTheSync() {
        Long novelId = imports.upsert(novelImport(7, "saga", "Author", List.of())).id();
        SourceFreshnessProjection moved =
                new SourceFreshnessProjection(13, new BigDecimal("13"), Instant.parse("2026-11-03T08:00:00Z"));
        NovelImportRequest completed = new NovelImportRequest(SOURCE, 7, "saga", "Saga", "Author", "Now over", null,
                NovelStatus.COMPLETED, false, List.of(), moved);

        imports.refresh(novelId, completed);

        NovelEntity stored = stored(novelId);
        assertThat(stored.getStatus()).isEqualTo(NovelStatus.COMPLETED);
        assertThat(stored.getDescription()).isEqualTo("Now over");
        assertThat(stored.getFreshness().sameAs(moved)).isTrue();
        assertThat(stored.getLastSyncedAt()).isNotNull();
    }

    @Test
    void storesAChapterOnceAndReportsItsNumbers() {
        Long novelId = imports.upsert(novelImport(7, "saga", "Author", List.of())).id();
        ChapterImportRequest first = new ChapterImportRequest(novelId, 1, new BigDecimal("1.00"), "Opening", "Text");

        assertThat(imports.addChapter(first)).isTrue();
        assertThat(imports.chapterNumbers(novelId)).containsExactly(1);
        assertThat(imports.highestChapterNumber(novelId)).isEqualTo(1);
        assertThat(imports.hasChapter(novelId, 1)).isTrue();

        assertThat(imports.addChapter(first)).isFalse();
    }

    @Test
    void refusesAChapterOfAnUnknownNovel() {
        ChapterImportRequest orphan = new ChapterImportRequest(-1L, 1, BigDecimal.ONE, "Opening", "Text");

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
    }

    private NovelEntity stored(Long novelId) {
        entities.flush();
        entities.clear();

        return entities.getEntityManager()
                .createQuery("select n from NovelEntity n left join fetch n.genres where n.id = :id", NovelEntity.class)
                .setParameter("id", novelId)
                .getSingleResult();
    }

    private static NovelImportRequest novelImport(long sourceId, String slug, String author, List<String> genres) {
        return new NovelImportRequest(SOURCE, sourceId, slug, "Title " + slug, author, "Description", null,
                NovelStatus.ONGOING, false, genres, FRESHNESS);
    }
}
