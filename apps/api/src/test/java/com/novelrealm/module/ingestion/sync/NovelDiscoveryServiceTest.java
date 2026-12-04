package com.novelrealm.module.ingestion.sync;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.novelrealm.module.catalog.novel.CatalogImportService;
import com.novelrealm.module.ingestion.source.IngestionProperties;
import com.novelrealm.module.ingestion.source.SourcePort;
import com.novelrealm.module.ingestion.source.SourcePageResponse;
import com.novelrealm.module.ingestion.source.SourceNovelResponse;
import com.novelrealm.module.ingestion.source.SourceUnavailableException;
import com.novelrealm.module.ingestion.sync.NovelDiscoveryService.DiscoverResult;

@ExtendWith(MockitoExtension.class)
class NovelDiscoveryServiceTest {

    private static final String SOURCE = "chikari";
    private static final int PAGE_SIZE = 2;
    private static final int CAP = 10;
    private static final IngestionProperties.Source SOURCE_SETTINGS =
            new IngestionProperties.Source("https://source.invalid", "agent");

    @Mock
    private SourcePort source;

    @Mock
    private CatalogImportService catalog;

    @Mock
    private NovelImportService importer;

    @Test
    void goesOnWithTheNextNovelsAfterAnImportFailsUnexpectedly() {
        when(source.sourceKey()).thenReturn(SOURCE);
        when(source.listCatalog("added", 0, PAGE_SIZE)).thenReturn(page(0, 2, card(1, "broken"), card(2, "fine")));
        when(importer.importNovel("broken")).thenThrow(new IllegalStateException("unexpected"));

        DiscoverResult result = discoverer(CAP).discoverNew();

        assertThat(result).isEqualTo(new DiscoverResult(2, 1, 1));
        verify(importer).importNovel("fine");
    }

    @Test
    void leavesOutTheAdultAndTheImportedNovels() {
        SourceNovelResponse adult =
                new SourceNovelResponse(3, "adult", "", "", "", null, "", true, 0, null, null, List.of());
        when(source.sourceKey()).thenReturn(SOURCE);
        when(source.listCatalog("added", 0, PAGE_SIZE)).thenReturn(page(0, 2, adult, card(4, "known")));
        when(catalog.isImported(SOURCE, 4)).thenReturn(true);

        assertThat(discoverer(CAP).discoverNew()).isEqualTo(new DiscoverResult(2, 0, 0));
        verify(importer, never()).importNovel("adult");
        verify(importer, never()).importNovel("known");
    }

    @Test
    void browsesPageAfterPageUntilTheCap() {
        when(source.sourceKey()).thenReturn(SOURCE);
        when(source.listCatalog("added", 0, PAGE_SIZE)).thenReturn(page(0, 6, card(1, "one"), card(2, "two")));
        when(source.listCatalog("added", PAGE_SIZE, PAGE_SIZE))
                .thenReturn(page(PAGE_SIZE, 6, card(3, "three"), card(4, "four")));

        assertThat(discoverer(3).discoverNew()).isEqualTo(new DiscoverResult(4, 3, 0));
        verify(importer, never()).importNovel("four");
    }

    @Test
    void stopsWhenTheCatalogueIsOutOfReach() {
        when(source.listCatalog("added", 0, PAGE_SIZE)).thenThrow(new SourceUnavailableException("down"));

        assertThat(discoverer(CAP).discoverNew()).isEqualTo(new DiscoverResult(0, 0, 0));
    }

    @Test
    void discoversNothingWithoutRoomForANovel() {
        assertThat(discoverer(0).discoverNew()).isEqualTo(new DiscoverResult(0, 0, 0));
    }

    private NovelDiscoveryService discoverer(int cap) {
        return new NovelDiscoveryService(source, catalog, importer,
                new IngestionProperties(true, 0, PAGE_SIZE, cap, true, 0, SOURCE_SETTINGS));
    }

    private static SourcePageResponse<SourceNovelResponse> page(int offset, int total, SourceNovelResponse... novels) {
        return new SourcePageResponse<>(List.of(novels), total, offset, PAGE_SIZE);
    }

    private static SourceNovelResponse card(long sourceId, String slug) {
        return new SourceNovelResponse(sourceId, slug, "", "", "", null, "", false, 0, null, null, List.of());
    }
}
