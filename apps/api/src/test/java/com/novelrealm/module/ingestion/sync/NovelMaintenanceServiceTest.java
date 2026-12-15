package com.novelrealm.module.ingestion.sync;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.novelrealm.module.catalog.edition.SourceFreshnessProjection;
import com.novelrealm.module.catalog.novel.CatalogImportService;
import com.novelrealm.module.catalog.novel.SourcedNovelResponse;
import com.novelrealm.module.ingestion.source.IngestionProperties;
import com.novelrealm.module.ingestion.source.SourcePort;
import com.novelrealm.module.ingestion.source.SourceChapterResponse;
import com.novelrealm.module.ingestion.source.SourcePageResponse;
import com.novelrealm.module.ingestion.source.SourceChapterEntryResponse;
import com.novelrealm.module.ingestion.source.SourceNovelResponse;
import com.novelrealm.module.ingestion.sync.NovelMaintenanceService.MaintenanceResult;

@ExtendWith(MockitoExtension.class)
class NovelMaintenanceServiceTest {

    private static final String SOURCE = "chikari";
    private static final int SOURCE_PAGE_SIZE = 100;
    private static final Instant LAST_CHAPTER_AT = Instant.parse("2026-11-02T08:00:00Z");
    private static final IngestionProperties PROPERTIES = new IngestionProperties(true, 0, 24, 10, true, 0,
            new IngestionProperties.Source("https://source.invalid", "agent"));

    @Mock
    private SourcePort source;

    @Mock
    private CatalogImportService catalog;

    private NovelMaintenanceService maintainer;

    @BeforeEach
    void createMaintainer() {
        maintainer = new NovelMaintenanceService(source, catalog,
                new ChapterDownloadService(source, catalog, PROPERTIES));
        when(source.sourceKey()).thenReturn(SOURCE);
    }

    @Test
    void checksAnUnchangedNovelWithoutAnyChapterRequest() {
        when(catalog.novelsOfSource(SOURCE)).thenReturn(List.of(stored(1L, "saga", 3)));
        when(source.fetchNovel("saga")).thenReturn(sourceNovel("saga", 3));

        assertThat(maintainer.syncExisting()).isEqualTo(new MaintenanceResult(1, 1, 0, 0, 0));
        verify(catalog).markChecked(1L);
        verify(source, never()).listChapters(any(), anyInt(), anyInt());
        verify(catalog, never()).announceChapters(any(), any());
    }

    @Test
    void pullsTheChaptersAboveTheHighestStoredThenRefreshesTheNovel() {
        when(catalog.novelsOfSource(SOURCE)).thenReturn(List.of(stored(1L, "saga", 2)));
        when(source.fetchNovel("saga")).thenReturn(sourceNovel("saga", 3));
        when(catalog.highestChapterNumber(1L)).thenReturn(2);
        when(source.listChapters("saga", 0, SOURCE_PAGE_SIZE)).thenReturn(new SourcePageResponse<>(
                List.of(chapter("1"), chapter("2"), chapter("2.5"), chapter("3")), 4, 0, SOURCE_PAGE_SIZE));
        when(source.fetchChapter("saga", new BigDecimal("3")))
                .thenReturn(new SourceChapterResponse(new BigDecimal("3"), "Three", "Text", false));
        when(catalog.addChapter(any())).thenReturn(true);

        assertThat(maintainer.syncExisting()).isEqualTo(new MaintenanceResult(1, 0, 1, 1, 0));
        verify(catalog).addChapter(argThat(chapter -> chapter.chapterNumber() == 3));
        verify(catalog).refresh(eq(1L), argThat(novel -> Objects.equals(novel.freshness().chapterCount(), 3)));
        verify(catalog).announceChapters(1L, List.of(3));
    }

    @Test
    void refreshesANovelWhoseChaptersMembersReportWithoutPullingAny() {
        when(catalog.novelsOfSource(SOURCE)).thenReturn(List.of(stored(1L, "saga", 2)));
        when(source.fetchNovel("saga")).thenReturn(sourceNovel("saga", 3));
        when(catalog.chaptersFromReports(1L)).thenReturn(true);

        assertThat(maintainer.syncExisting()).isEqualTo(new MaintenanceResult(1, 0, 0, 0, 0));
        verify(source, never()).listChapters(any(), anyInt(), anyInt());
        verify(catalog).refresh(eq(1L), argThat(novel -> Objects.equals(novel.freshness().chapterCount(), 3)));
        verify(catalog, never()).announceChapters(any(), any());
    }

    @Test
    void countsAFailedNovelAndGoesOnWithTheOthers() {
        when(catalog.novelsOfSource(SOURCE)).thenReturn(List.of(stored(1L, "broken", 3), stored(2L, "saga", 3)));
        when(source.fetchNovel("broken")).thenThrow(new IllegalStateException("unexpected"));
        when(source.fetchNovel("saga")).thenReturn(sourceNovel("saga", 3));

        assertThat(maintainer.syncExisting()).isEqualTo(new MaintenanceResult(2, 1, 0, 0, 1));
        verify(catalog).markChecked(2L);
    }

    private static SourcedNovelResponse stored(Long id, String slug, int chapterCount) {
        return new SourcedNovelResponse(id, slug,
                new SourceFreshnessProjection(chapterCount, new BigDecimal(chapterCount), LAST_CHAPTER_AT));
    }

    private static SourceNovelResponse sourceNovel(String slug, int chapterCount) {
        return new SourceNovelResponse(42, slug, "Saga", "Author", "Text", null, "releasing", false, chapterCount,
                new BigDecimal(chapterCount), LAST_CHAPTER_AT, List.of());
    }

    private static SourceChapterEntryResponse chapter(String number) {
        return new SourceChapterEntryResponse(new BigDecimal(number), "");
    }
}
