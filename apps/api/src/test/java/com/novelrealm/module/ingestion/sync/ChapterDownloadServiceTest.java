package com.novelrealm.module.ingestion.sync;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import com.novelrealm.module.catalog.novel.CatalogImportService;
import com.novelrealm.module.catalog.chapter.ChapterImportRequest;
import com.novelrealm.module.ingestion.source.IngestionProperties;
import com.novelrealm.module.ingestion.source.SourcePort;
import com.novelrealm.module.ingestion.source.SourceChapterResponse;
import com.novelrealm.module.ingestion.source.SourcePageResponse;
import com.novelrealm.module.ingestion.source.SourceChapterEntryResponse;
import com.novelrealm.module.ingestion.source.SourceUnavailableException;
import com.novelrealm.module.ingestion.sync.ChapterDownloadService.Outcome;

@ExtendWith(MockitoExtension.class)
class ChapterDownloadServiceTest {

    private static final int SOURCE_PAGE_SIZE = 100;
    private static final Long NOVEL_ID = 5L;
    private static final BigDecimal SEVEN = new BigDecimal("7");
    private static final IngestionProperties PROPERTIES = new IngestionProperties(true, 0, 24, 10, true, 0,
            new IngestionProperties.Source("https://source.invalid", "agent"));

    @Mock
    private SourcePort source;

    @Mock
    private CatalogImportService catalog;

    private ChapterDownloadService downloader;

    @BeforeEach
    void createDownloader() {
        downloader = new ChapterDownloadService(source, catalog, PROPERTIES);
    }

    @Test
    void visitsTheChaptersPageAfterPage() {
        when(source.listChapters("saga", 0, SOURCE_PAGE_SIZE)).thenReturn(new SourcePageResponse<>(
                List.of(chapter("1"), chapter("2")), 3, 0, SOURCE_PAGE_SIZE));
        when(source.listChapters("saga", SOURCE_PAGE_SIZE, SOURCE_PAGE_SIZE)).thenReturn(new SourcePageResponse<>(
                List.of(chapter("3")), 3, SOURCE_PAGE_SIZE, SOURCE_PAGE_SIZE));
        List<SourceChapterEntryResponse> visited = new ArrayList<>();

        downloader.forEachListed("saga", visited::add);

        assertThat(visited).extracting(SourceChapterEntryResponse::title).containsExactly("1", "2", "3");
    }

    @Test
    void storesABlankTitleWhenTheSourceGivesNoneAtTheAddressOfTheChapterThere() {
        when(source.fetchChapter("saga", SEVEN)).thenReturn(new SourceChapterResponse(SEVEN, " ", "Text", false));
        when(source.chapterAddress("saga", SEVEN)).thenReturn("/novels/saga/7");
        when(catalog.addChapter(any())).thenReturn(true);

        assertThat(downloader.download(NOVEL_ID, "saga", SEVEN, 7)).isEqualTo(Outcome.STORED);

        ArgumentCaptor<ChapterImportRequest> stored = ArgumentCaptor.forClass(ChapterImportRequest.class);
        verify(catalog).addChapter(stored.capture());
        assertThat(stored.getValue())
                .isEqualTo(new ChapterImportRequest(NOVEL_ID, 7, SEVEN, "/novels/saga/7", "", "Text"));
    }

    @Test
    void storesTheTitleTheSourceGives() {
        when(source.fetchChapter("saga", SEVEN)).thenReturn(
                new SourceChapterResponse(SEVEN, "Chapter 7 - The Tide", "Text", false));
        when(catalog.addChapter(any())).thenReturn(true);

        downloader.download(NOVEL_ID, "saga", SEVEN, 7);

        ArgumentCaptor<ChapterImportRequest> stored = ArgumentCaptor.forClass(ChapterImportRequest.class);
        verify(catalog).addChapter(stored.capture());
        assertThat(stored.getValue().title()).isEqualTo("Chapter 7 - The Tide");
    }

    @Test
    void withholdsALockedChapterAndOneAnotherRunStored() {
        when(source.fetchChapter("saga", SEVEN)).thenReturn(new SourceChapterResponse(SEVEN, "Seven", "", true));

        assertThat(downloader.download(NOVEL_ID, "saga", SEVEN, 7)).isEqualTo(Outcome.WITHHELD);
        verify(catalog, never()).addChapter(any());

        when(source.fetchChapter("saga", SEVEN)).thenReturn(new SourceChapterResponse(SEVEN, "Seven", "Text", false));
        when(catalog.addChapter(any())).thenReturn(false);

        assertThat(downloader.download(NOVEL_ID, "saga", SEVEN, 7)).isEqualTo(Outcome.WITHHELD);
    }

    @Test
    void failsAChapterTheCatalogueRefuses() {
        when(source.fetchChapter("saga", SEVEN)).thenReturn(new SourceChapterResponse(SEVEN, "Seven", "Text", false));
        when(catalog.addChapter(any())).thenThrow(new DataIntegrityViolationException("numeric field overflow"));

        assertThat(downloader.download(NOVEL_ID, "saga", SEVEN, 7)).isEqualTo(Outcome.FAILED);
    }

    @Test
    void failsAChapterTheSourceCannotGive() {
        when(source.fetchChapter("saga", SEVEN)).thenThrow(new SourceUnavailableException("down"));

        assertThat(downloader.download(NOVEL_ID, "saga", SEVEN, 7)).isEqualTo(Outcome.FAILED);
    }

    @Test
    void announcesTheChaptersARunStored() {
        downloader.announce(1L, "saga", List.of(3, 4));

        verify(catalog).announceChapters(1L, List.of(3, 4));
    }

    @Test
    void announcesNothingForARunThatStoredNothing() {
        downloader.announce(1L, "saga", List.of());

        verify(catalog, never()).announceChapters(any(), any());
    }

    @Test
    void anAnnouncementThatFailsFailsNeitherTheNovelNorTheRun() {
        doThrow(new IllegalStateException("database down")).when(catalog).announceChapters(1L, List.of(3));

        assertThatNoException().isThrownBy(() -> downloader.announce(1L, "saga", List.of(3)));
    }

    private static SourceChapterEntryResponse chapter(String number) {
        return new SourceChapterEntryResponse(new BigDecimal(number), number);
    }
}
