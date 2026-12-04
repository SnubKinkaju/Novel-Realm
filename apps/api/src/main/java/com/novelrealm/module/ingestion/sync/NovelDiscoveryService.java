package com.novelrealm.module.ingestion.sync;

import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.novelrealm.module.catalog.novel.CatalogImportService;
import com.novelrealm.module.ingestion.source.IngestionProperties;
import com.novelrealm.module.ingestion.source.SourceNovelResponse;
import com.novelrealm.module.ingestion.source.SourcePageResponse;
import com.novelrealm.module.ingestion.source.SourcePort;
import com.novelrealm.module.ingestion.source.SourceUnavailableException;

/**
 * Imports the novels of the source the catalogue lacks, up to {@code discoveryCap} per run. The catalogue of the source
 * is browsed newest first: once the mirror is complete these are the new titles, and until then each run goes a slice
 * further down, the titles taken already being skipped.
 */
@Service
class NovelDiscoveryService {

    private static final Logger log = LoggerFactory.getLogger(NovelDiscoveryService.class);

    private static final String NEWEST_FIRST = "added";

    record DiscoverResult(int scanned, int added, int failed) {
    }

    private final SourcePort source;
    private final CatalogImportService catalog;
    private final NovelImportService importer;
    private final IngestionProperties properties;

    NovelDiscoveryService(SourcePort source, CatalogImportService catalog, NovelImportService importer,
            IngestionProperties properties) {
        this.source = source;
        this.catalog = catalog;
        this.importer = importer;
        this.properties = properties;
    }

    DiscoverResult discoverNew() {
        int maxToAdd = properties.discoveryCap();

        if (maxToAdd <= 0) {
            return new DiscoverResult(0, 0, 0);
        }

        log.info("Discovery: up to {} new title(s) to add.", maxToAdd);

        Discovery discovery = new Discovery(maxToAdd);
        discovery.browseCatalogue();

        log.info("Discovery done: {} scanned, {} added, {} failed.", discovery.scanned, discovery.added,
                discovery.failed);
        return new DiscoverResult(discovery.scanned, discovery.added, discovery.failed);
    }

    /** A page of the catalogue, or none when the source cannot give it, which ends the discovery of this run. */
    private Optional<SourcePageResponse<SourceNovelResponse>> catalogPage(int offset) {
        try {
            return Optional.of(source.listCatalog(NEWEST_FIRST, offset, properties.catalogPageSize()));
        } catch (SourceUnavailableException ex) {
            log.warn("Discovery: catalog out of reach (offset={}), run stopped ({}).", offset, ex.getMessage());

            return Optional.empty();
        }
    }

    /** The novels of one discovery, and what became of them. */
    private final class Discovery {

        private final int maxToAdd;
        private int scanned;
        private int added;
        private int failed;

        Discovery(int maxToAdd) {
            this.maxToAdd = maxToAdd;
        }

        private boolean wantsMore() {
            return added < maxToAdd;
        }

        /** Page after page, until the cap, the end of the catalogue, or a page the source cannot give. */
        void browseCatalogue() {
            int offset = 0;
            boolean more = true;

            while (more && wantsMore()) {
                Optional<SourcePageResponse<SourceNovelResponse>> page = catalogPage(offset);

                if (page.isEmpty()) {
                    return;
                }

                browse(page.get());
                more = page.get().hasMore();
                offset += properties.catalogPageSize();
            }
        }

        private void browse(SourcePageResponse<SourceNovelResponse> page) {
            for (SourceNovelResponse card : page.items()) {
                scanned++;

                if (!wantsMore()) {
                    return;
                }

                if (isWanted(card)) {
                    importSafely(card.slug());
                }
            }
        }

        private boolean isWanted(SourceNovelResponse card) {
            boolean skippedAsAdult = properties.skipNsfw() && card.nsfw();

            return !skippedAsAdult && !catalog.isImported(source.sourceKey(), card.sourceId());
        }

        /** One import that fails, whatever the reason, is counted and does not stop the others. */
        private void importSafely(String slug) {
            try {
                importer.importNovel(slug);
                added++;
            } catch (SourceUnavailableException ex) {
                log.warn("Discovery: import of '{}' failed ({}).", slug, ex.getMessage());
                failed++;
            } catch (RuntimeException ex) {
                log.error("Discovery: unexpected error on '{}': {}", slug, ex.getMessage(), ex);
                failed++;
            }
        }
    }
}
