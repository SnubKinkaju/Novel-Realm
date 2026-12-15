package com.novelrealm.module.ingestion.sync;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.novelrealm.module.catalog.novel.CatalogImportService;
import com.novelrealm.module.catalog.novel.SourcedNovelResponse;
import com.novelrealm.module.ingestion.source.SourceChapterEntryResponse;
import com.novelrealm.module.ingestion.source.SourceNovelResponse;
import com.novelrealm.module.ingestion.source.SourcePort;
import com.novelrealm.module.ingestion.source.SourceUnavailableException;
import com.novelrealm.module.ingestion.sync.ChapterDownloadService.Outcome;

/**
 * Keeps the stored novels of the source up to date. One detail request per novel tells whether anything changed at
 * the source; only then are the chapters above the highest stored one requested, unless members' reports store the
 * chapters of the novel. A novel that fails is counted and left for the next run, without stopping the others.
 */
@Service
class NovelMaintenanceService {

    private static final Logger log = LoggerFactory.getLogger(NovelMaintenanceService.class);

    /**
     * The maintenance of the stored novels.
     *
     * @param novelsUnchanged the novels whose freshness had not moved, checked without a chapter request
     * @param novelsUpdated   the novels that received at least one chapter
     * @param failed          the novels that failed, left for the next run
     */
    record MaintenanceResult(
            int novelsChecked,
            int novelsUnchanged,
            int novelsUpdated,
            int importedChapters,
            int failed) {
    }

    private final SourcePort source;
    private final CatalogImportService catalog;
    private final ChapterDownloadService chapters;

    NovelMaintenanceService(SourcePort source, CatalogImportService catalog, ChapterDownloadService chapters) {
        this.source = source;
        this.catalog = catalog;
        this.chapters = chapters;
    }

    MaintenanceResult syncExisting() {
        List<SourcedNovelResponse> novels = catalog.novelsOfSource(source.sourceKey());
        log.info("Maintenance: {} novel(s) of '{}' to check.", novels.size(), source.sourceKey());

        Tally tally = new Tally();
        novels.forEach(novel -> maintainSafely(novel, tally));
        return new MaintenanceResult(novels.size(), tally.unchanged, tally.updated, tally.importedChapters,
                tally.failed);
    }

    private void maintainSafely(SourcedNovelResponse novel, Tally tally) {
        try {
            maintain(novel, tally);
        } catch (SourceUnavailableException ex) {
            log.warn("Maintenance: '{}' skipped this run ({}).", novel.slug(), ex.getMessage());
            tally.failed++;
        } catch (RuntimeException ex) {
            log.error("Maintenance: unexpected error on '{}': {}", novel.slug(), ex.getMessage(), ex);
            tally.failed++;
        }
    }

    private void maintain(SourcedNovelResponse stored, Tally tally) {
        SourceNovelResponse current = source.fetchNovel(stored.slug());

        if (stored.freshness().sameAs(current.freshness())) {
            catalog.markChecked(stored.id());
            tally.unchanged++;

            return;
        }

        List<Integer> added = catalog.chaptersFromReports(stored.id()) ? List.of() : pullNewChapters(stored);
        tally.importedChapters += added.size();
        catalog.refresh(stored.id(), current.toImport(source.sourceKey(), source.novelAddress(current.slug())));
        chapters.announce(stored.id(), stored.slug(), added);

        if (!added.isEmpty()) {
            tally.updated++;
        }
    }

    /** The numbers of the chapters stored. */
    private List<Integer> pullNewChapters(SourcedNovelResponse stored) {
        int highest = catalog.highestChapterNumber(stored.id());
        List<Integer> imported = new ArrayList<>();
        chapters.forEachListed(stored.slug(), chapter -> {
            if (pullIfNew(stored, chapter, highest)) {
                imported.add(chapter.chapterNumber().getAsInt());
            }
        });

        return imported;
    }

    /**
     * Downloads a chapter above the highest stored one, unless it was stored meanwhile.
     *
     * @return whether the chapter was stored
     */
    private boolean pullIfNew(SourcedNovelResponse stored, SourceChapterEntryResponse chapter, int highest) {
        OptionalInt number = chapter.chapterNumber();

        if (number.isEmpty() || number.getAsInt() <= highest
                || catalog.hasChapter(stored.id(), number.getAsInt())) {
            return false;
        }

        Outcome outcome = chapters.download(stored.id(), stored.slug(), chapter.number(), number.getAsInt());
        chapters.pause();

        return outcome == Outcome.STORED;
    }

    private static final class Tally {
        private int unchanged;
        private int updated;
        private int importedChapters;
        private int failed;
    }
}
