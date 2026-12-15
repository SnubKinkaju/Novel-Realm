package com.novelrealm.module.ingestion.sync;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.function.Consumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import com.novelrealm.module.catalog.novel.CatalogImportService;
import com.novelrealm.module.catalog.chapter.ChapterImportRequest;
import com.novelrealm.module.ingestion.source.IngestionProperties;
import com.novelrealm.module.ingestion.source.SourceChapterEntryResponse;
import com.novelrealm.module.ingestion.source.SourceChapterResponse;
import com.novelrealm.module.ingestion.source.SourcePageResponse;
import com.novelrealm.module.ingestion.source.SourcePort;
import com.novelrealm.module.ingestion.source.SourceUnavailableException;

/**
 * The chapters of a novel at the source: listing them, storing one in the catalogue, and announcing those a run
 * stored.
 */
@Service
class ChapterDownloadService {

    private static final Logger log = LoggerFactory.getLogger(ChapterDownloadService.class);

    /** The largest page the source accepts. */
    private static final int CHAPTER_PAGE_SIZE = 100;

    /** A bound on the pages of one novel, so that a source that always announces more cannot loop forever. */
    private static final int MAX_CHAPTER_PAGES = 1000;

    /** What became of a chapter to download. */
    enum Outcome {
        STORED,
        /** Locked or empty at the source, or stored meanwhile by another run: a later import tries it again. */
        WITHHELD,
        /** The source could not give it, which a later run tries again, or the catalogue refused its data. */
        FAILED
    }

    private final SourcePort source;
    private final CatalogImportService catalog;
    private final IngestionProperties properties;

    ChapterDownloadService(SourcePort source, CatalogImportService catalog, IngestionProperties properties) {
        this.source = source;
        this.catalog = catalog;
        this.properties = properties;
    }

    /** Hands each chapter the source lists for a novel to the visitor, page after page. */
    void forEachListed(String slug, Consumer<SourceChapterEntryResponse> visitor) {
        int offset = 0;
        boolean more = true;

        for (int pages = 0; more && pages < MAX_CHAPTER_PAGES; pages++) {
            SourcePageResponse<SourceChapterEntryResponse> page = source.listChapters(slug, offset, CHAPTER_PAGE_SIZE);
            page.items().forEach(visitor);
            more = page.hasMore();
            offset += CHAPTER_PAGE_SIZE;
        }
    }

    /** Fetches the text of a chapter and stores it under its number in the catalogue, at its address at the source. */
    Outcome download(Long novelId, String slug, BigDecimal sourceNumber, int chapterNumber) {
        try {
            SourceChapterResponse chapter = source.fetchChapter(slug, sourceNumber);

            if (chapter.isEmptyOrLocked()) {
                return Outcome.WITHHELD;
            }

            // A blank title is stored blank: each client names the chapter by its number, in its own language.
            String title = chapter.title().isBlank() ? "" : chapter.title();
            boolean stored = catalog.addChapter(new ChapterImportRequest(novelId, chapterNumber, sourceNumber,
                    source.chapterAddress(slug, sourceNumber), title, chapter.body()));
            return stored ? Outcome.STORED : Outcome.WITHHELD;
        } catch (SourceUnavailableException ex) {
            log.warn("Chapter {} of '{}' not fetched: {}", chapterNumber, slug, ex.getMessage());

            return Outcome.FAILED;
        } catch (DataIntegrityViolationException ex) {
            log.warn("Chapter {} of '{}' not stored: {}", chapterNumber, slug, ex.getMessage());

            return Outcome.FAILED;
        }
    }

    /**
     * Has the catalogue tell the readers of a novel of the chapters a run stored. The chapters are stored whatever
     * comes of it: a failure is logged, and fails neither the novel nor the run.
     */
    void announce(Long novelId, String slug, Collection<Integer> storedNumbers) {
        if (storedNumbers.isEmpty()) {
            return;
        }

        try {
            catalog.announceChapters(novelId, storedNumbers);
        } catch (RuntimeException ex) {
            log.error("New chapters of '{}' not announced: {}", slug, ex.getMessage(), ex);
        }
    }

    /**
     * Waits between two downloads, to spare the source.
     *
     * @throws SourceUnavailableException when the thread is interrupted, which stops the import
     */
    void pause() {
        long millis = properties.delayMs();

        if (millis <= 0) {
            return;
        }

        try {
            Thread.sleep(millis);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();

            throw new SourceUnavailableException("Ingestion interrupted during its pause", ex);
        }
    }
}
