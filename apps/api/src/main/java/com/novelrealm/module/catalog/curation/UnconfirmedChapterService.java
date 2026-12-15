package com.novelrealm.module.catalog.curation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.catalog.chapter.ChapterIndexService;
import com.novelrealm.module.catalog.edition.EditionChapterService;
import com.novelrealm.module.catalog.edition.EditionResponse;
import com.novelrealm.module.catalog.edition.EditionService;
import com.novelrealm.module.catalog.edition.EditionService.SourcePage;

/**
 * The removal of the chapters of an edition that one member's report alone vouches for, as an administrator does with
 * the chapters a lying member made up. It waits for the reports of the edition's page under way, so that none confirms
 * a chapter as it goes; a chapter that exists at the source comes back with the next report.
 */
@Service
class UnconfirmedChapterService {

    private static final Logger log = LoggerFactory.getLogger(UnconfirmedChapterService.class);

    private final EditionService editions;
    private final EditionChapterService editionChapters;
    private final ChapterIndexService chapterIndex;

    UnconfirmedChapterService(EditionService editions, EditionChapterService editionChapters,
            ChapterIndexService chapterIndex) {
        this.editions = editions;
        this.editionChapters = editionChapters;
        this.chapterIndex = chapterIndex;
    }

    /**
     * Removes the unconfirmed chapters of the edition.
     *
     * @throws com.novelrealm.module.catalog.edition.EditionNotFoundException when the edition does not exist
     */
    @Transactional
    UnconfirmedChapterPurgeResponse remove(Long editionId) {
        EditionResponse edition = editions.requireEdition(editionId);
        editions.lockAddress(new SourcePage(edition.source(), edition.address()));

        int removed = editionChapters.removeUnconfirmedChapters(editionId);

        if (removed > 0) {
            chapterIndex.forgetAfterCommit(edition.novelId());
            log.info("{} unconfirmed chapters of edition {} removed.", removed, editionId);
        }

        return new UnconfirmedChapterPurgeResponse(editionId, removed);
    }
}
