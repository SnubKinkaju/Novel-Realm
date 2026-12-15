package com.novelrealm.module.ingestion.sync;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.novelrealm.module.catalog.novel.CatalogImportService;
import com.novelrealm.module.catalog.novel.NovelImportResponse;
import com.novelrealm.module.ingestion.source.SourceChapterEntryResponse;
import com.novelrealm.module.ingestion.source.SourceNovelResponse;
import com.novelrealm.module.ingestion.source.SourcePort;
import com.novelrealm.module.ingestion.sync.ChapterDownloadService.Outcome;

/**
 * Imports one novel, or completes it: stores the novel and its genres, then every chapter the catalogue lacks. Running
 * it again stores nothing twice. There is no transaction around it: each chapter is stored on its own, so that an
 * import cut short at chapter 1800 of 3000 keeps 1799, and the next run goes on from there. A novel members reported
 * with its chapters before the import keeps them as the reports number them: the import stores none.
 */
@Service
class NovelImportService {

    private static final Logger log = LoggerFactory.getLogger(NovelImportService.class);

    /**
     * The import of one novel.
     *
     * @param created          whether the catalogue did not hold the novel before
     * @param importedChapters the chapters stored
     * @param skippedLocked    the chapters left out as locked or empty
     * @param skippedDecimal   the chapters left out for their decimal number
     * @param failed           the chapters the source could not give
     */
    record ImportResult(
            String slug,
            boolean created,
            int importedChapters,
            int skippedLocked,
            int skippedDecimal,
            int failed) {
    }

    private final SourcePort source;
    private final CatalogImportService catalog;
    private final ChapterDownloadService chapters;
    private final IngestionProgressService progress;

    NovelImportService(SourcePort source, CatalogImportService catalog, ChapterDownloadService chapters,
            IngestionProgressService progress) {
        this.source = source;
        this.catalog = catalog;
        this.chapters = chapters;
        this.progress = progress;
    }

    ImportResult importNovel(String slug) {
        log.info("Import of '{}': fetching its detail.", slug);
        progress.start(slug);

        try {
            return importTracked(slug);
        } finally {
            progress.finish(slug);
        }
    }

    private ImportResult importTracked(String slug) {
        SourceNovelResponse novel = source.fetchNovel(slug);
        progress.enter(ImportStatus.LISTING_CHAPTERS, novel.title(), novel.chapterCount());
        NovelImportResponse stored = catalog.upsert(
                novel.toImport(source.sourceKey(), source.novelAddress(novel.slug())));

        if (catalog.chaptersFromReports(stored.id())) {
            catalog.recordSync(stored.id(), novel.freshness());
            log.info("Import of '{}' done: its chapters are those members report.", slug);

            return new ImportResult(slug, stored.created(), 0, 0, 0, 0);
        }

        // The chapters stored already count as done, so that the progress shows the novel as it stands.
        Set<Integer> storedNumbers = catalog.chapterNumbers(stored.id());
        progress.progress(storedNumbers.size(), 0);
        progress.enter(ImportStatus.DOWNLOADING, novel.title(), novel.chapterCount());
        NovelDownload download = new NovelDownload(stored.id(), slug, storedNumbers);
        chapters.forEachListed(slug, download::take);

        progress.enter(ImportStatus.FINISHING, novel.title(), novel.chapterCount());
        catalog.recordSync(stored.id(), novel.freshness());
        chapters.announce(stored.id(), slug, download.storedInRun);
        ImportResult result = download.result(stored.created());
        log.info("Import of '{}' done: +{} chapter(s) (locked or empty={}, decimal={}, failed={}).",
                slug, result.importedChapters(), result.skippedLocked(), result.skippedDecimal(), result.failed());
        return result;
    }

    /** The chapters of one import, and what became of them. */
    private final class NovelDownload {

        private final Long novelId;
        private final String slug;
        private final Set<Integer> storedNumbers;
        private final List<Integer> storedInRun = new ArrayList<>();
        private int imported;
        private int skippedLocked;
        private int skippedDecimal;
        private int failed;

        NovelDownload(Long novelId, String slug, Set<Integer> storedNumbers) {
            this.novelId = novelId;
            this.slug = slug;
            this.storedNumbers = new HashSet<>(storedNumbers);
        }

        void take(SourceChapterEntryResponse chapter) {
            OptionalInt number = chapter.chapterNumber();

            if (number.isEmpty()) {
                skippedDecimal++;
                progress.progress(0, 1);

                return;
            }

            if (storedNumbers.contains(number.getAsInt())) {
                return;
            }

            count(chapters.download(novelId, slug, chapter.number(), number.getAsInt()), number.getAsInt());
            chapters.pause();
        }

        private void count(Outcome outcome, int number) {
            switch (outcome) {
                case STORED -> {
                    storedNumbers.add(number);
                    storedInRun.add(number);
                    imported++;
                    progress.progress(1, 0);
                }
                case WITHHELD -> {
                    skippedLocked++;
                    progress.progress(0, 1);
                }
                case FAILED -> failed++;
            }
        }

        ImportResult result(boolean created) {
            return new ImportResult(slug, created, imported, skippedLocked, skippedDecimal, failed);
        }
    }
}
