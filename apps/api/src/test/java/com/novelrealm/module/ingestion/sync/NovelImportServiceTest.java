package com.novelrealm.module.ingestion.sync;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.novelrealm.module.catalog.novel.CatalogImportService;
import com.novelrealm.module.catalog.novel.NovelImportResponse;
import com.novelrealm.module.catalog.novel.NovelStatus;
import com.novelrealm.module.ingestion.source.IngestionProperties;
import com.novelrealm.module.ingestion.source.SourcePort;
import com.novelrealm.module.ingestion.source.SourceChapterResponse;
import com.novelrealm.module.ingestion.source.SourcePageResponse;
import com.novelrealm.module.ingestion.source.SourceChapterEntryResponse;
import com.novelrealm.module.ingestion.source.SourceNovelResponse;
import com.novelrealm.module.ingestion.source.SourceUnavailableException;
import com.novelrealm.module.ingestion.sync.NovelImportService.ImportResult;

@ExtendWith(MockitoExtension.class)
class NovelImportServiceTest {

    private static final String SOURCE = "chikari";
    private static final Long NOVEL_ID = 5L;
    private static final int SOURCE_PAGE_SIZE = 100;
    private static final IngestionProperties PROPERTIES = new IngestionProperties(true, 0, 24, 10, true, 0,
            new IngestionProperties.Source("https://source.invalid", "agent"));
    private static final SourceNovelResponse SAGA = new SourceNovelResponse(
            42, "saga", "Saga", "Author", "Text", null, "completed", false, 5,
            new BigDecimal("5"), Instant.parse("2026-11-02T08:00:00Z"), List.of("Fantasy"));

    @Mock
    private SourcePort source;

    @Mock
    private CatalogImportService catalog;

    private final IngestionProgressService progress = new IngestionProgressService();

    private NovelImportService importer;

    @BeforeEach
    void createImporter() {
        importer = new NovelImportService(source, catalog, new ChapterDownloadService(source, catalog, PROPERTIES),
                progress);
    }

    @Test
    void storesTheMissingChaptersAndCountsTheOthers() {
        when(source.sourceKey()).thenReturn(SOURCE);
        when(source.fetchNovel("saga")).thenReturn(SAGA);
        when(source.novelAddress("saga")).thenReturn("/novels/saga");
        when(catalog.upsert(any())).thenReturn(new NovelImportResponse(NOVEL_ID, true));
        when(catalog.chapterNumbers(NOVEL_ID)).thenReturn(Set.of(1));
        when(source.listChapters("saga", 0, SOURCE_PAGE_SIZE)).thenReturn(new SourcePageResponse<>(
                List.of(chapter("1"), chapter("1.5"), chapter("2"), chapter("3"), chapter("4")), 5, 0,
                SOURCE_PAGE_SIZE));
        when(source.fetchChapter("saga", new BigDecimal("2"))).thenReturn(body("2", "", true));
        when(source.fetchChapter("saga", new BigDecimal("3"))).thenReturn(body("3", "Text", false));
        when(source.fetchChapter("saga", new BigDecimal("4"))).thenThrow(new SourceUnavailableException("down"));
        when(catalog.addChapter(any())).thenReturn(true);

        ImportResult result = importer.importNovel("saga");

        assertThat(result).isEqualTo(new ImportResult("saga", true, 1, 1, 1, 1));
        verify(catalog).upsert(argThat(novel -> novel.status() == NovelStatus.COMPLETED && novel.sourceId() == 42
                && novel.address().equals("/novels/saga")));
        verify(catalog).recordSync(NOVEL_ID, SAGA.freshness());
        verify(catalog).announceChapters(NOVEL_ID, List.of(3));
        assertThat(progress.snapshot().active()).isNull();
    }

    @Test
    void leavesTheChaptersOfANovelMembersReportedFirstToTheirReports() {
        when(source.sourceKey()).thenReturn(SOURCE);
        when(source.fetchNovel("saga")).thenReturn(SAGA);
        when(source.novelAddress("saga")).thenReturn("/novels/saga");
        when(catalog.upsert(any())).thenReturn(new NovelImportResponse(NOVEL_ID, false));
        when(catalog.chaptersFromReports(NOVEL_ID)).thenReturn(true);

        ImportResult result = importer.importNovel("saga");

        assertThat(result).isEqualTo(new ImportResult("saga", false, 0, 0, 0, 0));
        verify(catalog).recordSync(NOVEL_ID, SAGA.freshness());
        verify(source, never()).listChapters(any(), anyInt(), anyInt());
        verify(catalog, never()).addChapter(any());
        assertThat(progress.snapshot().active()).isNull();
    }

    @Test
    void clearsTheProgressOfAnImportThatFails() {
        progress.enqueue("saga");
        when(source.fetchNovel("saga")).thenThrow(new SourceUnavailableException("down"));

        assertThatThrownBy(() -> importer.importNovel("saga")).isInstanceOf(SourceUnavailableException.class);

        assertThat(progress.snapshot().active()).isNull();
        assertThat(progress.snapshot().queue()).isEmpty();
    }

    private static SourceChapterEntryResponse chapter(String number) {
        return new SourceChapterEntryResponse(new BigDecimal(number), "");
    }

    private static SourceChapterResponse body(String number, String text, boolean locked) {
        return new SourceChapterResponse(new BigDecimal(number), "Title " + number, text, locked);
    }
}
