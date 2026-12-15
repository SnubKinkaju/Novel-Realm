package com.novelrealm.module.catalog.curation;

import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.catalog.edition.EditionService;
import com.novelrealm.module.catalog.failure.CatalogErrorKind;
import com.novelrealm.module.catalog.merge.WorkMergeLogService;
import com.novelrealm.module.catalog.merge.WorkMergeResponse;
import com.novelrealm.module.catalog.merge.WorksMergedEvent;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.novel.NovelCatalogService.MergedWorks;
import com.novelrealm.module.catalog.novel.NovelNotFoundException;

/**
 * The merge of two works by an administrator, in one transaction. The editions of the absorbed work move to the kept
 * work with their chapters, every module moves what it holds of the absorbed work on {@link WorksMergedEvent}, the
 * kept work takes the genres and the source of the absorbed one, whose row goes, and the log keeps the absorbed id,
 * which the reads of a novel follow from then on.
 *
 * <p>Both works are locked before the log is read, so that a merge asked twice at once finds, once the first is done,
 * the merge it repeats rather than a work that is gone.
 */
@Service
class WorkMergeService {

    private static final Logger log = LoggerFactory.getLogger(WorkMergeService.class);

    private final NovelCatalogService novels;
    private final EditionService editions;
    private final ChapterCatalogService chapters;
    private final WorkMergeLogService mergeLog;
    private final UserDirectoryService userDirectory;
    private final ApplicationEventPublisher events;

    WorkMergeService(NovelCatalogService novels, EditionService editions, ChapterCatalogService chapters,
            WorkMergeLogService mergeLog, UserDirectoryService userDirectory, ApplicationEventPublisher events) {
        this.novels = novels;
        this.editions = editions;
        this.chapters = chapters;
        this.mergeLog = mergeLog;
        this.userDirectory = userDirectory;
        this.events = events;
    }

    /**
     * Merges the absorbed work into the kept one, or answers the merge that did it already.
     *
     * @throws WorkMergeRefusedException when the two ids are one, when a merge absorbed either work into another, or
     *     when the ingestion imports both works
     * @throws NovelNotFoundException    when either work does not exist
     */
    @Transactional
    WorkMergeResponse merge(String adminEmail, WorkMergeRequest request) {
        Long keptId = request.keptNovelId();
        Long absorbedId = request.absorbedNovelId();

        if (keptId.equals(absorbedId)) {
            throw new WorkMergeRefusedException(CatalogErrorKind.WORK_MERGE_SAME_WORK);
        }

        Optional<MergedWorks> works = novels.lockForMerge(keptId, absorbedId);
        Optional<WorkMergeResponse> done = mergeLog.mergeThatAbsorbed(absorbedId);

        if (done.isPresent()) {
            return repeated(done.get(), keptId);
        }

        MergedWorks merged = works.orElseThrow(() -> missing(keptId, absorbedId));

        if (merged.bothFromASource()) {
            throw new WorkMergeRefusedException(CatalogErrorKind.WORK_MERGE_TWO_SOURCES);
        }

        return apply(adminEmail, keptId, absorbedId, merged.absorbedTitle());
    }

    private WorkMergeResponse apply(String adminEmail, Long keptId, Long absorbedId, String absorbedTitle) {
        Long adminId = userDirectory.requireIdByEmail(adminEmail);

        editions.moveEditions(absorbedId, keptId);
        chapters.moveToWork(absorbedId, keptId);
        events.publishEvent(new WorksMergedEvent(keptId, absorbedId));
        novels.absorb(keptId, absorbedId);

        log.info("Work {} merged into work {} by user {}.", absorbedId, keptId, adminId);

        return mergeLog.record(keptId, absorbedId, absorbedTitle, adminId);
    }

    /** The same merge asked again answers it; the absorbed work merged into another is refused. */
    private static WorkMergeResponse repeated(WorkMergeResponse done, Long keptId) {
        if (!done.keptNovelId().equals(keptId)) {
            throw new WorkMergeRefusedException(CatalogErrorKind.WORK_ABSORBED);
        }

        return done;
    }

    /** A kept work a merge absorbed is refused as such; otherwise the work that does not exist is named. */
    private RuntimeException missing(Long keptId, Long absorbedId) {
        if (mergeLog.mergeThatAbsorbed(keptId).isPresent()) {
            return new WorkMergeRefusedException(CatalogErrorKind.WORK_ABSORBED);
        }

        return new NovelNotFoundException(novels.exists(keptId) ? absorbedId : keptId);
    }
}
