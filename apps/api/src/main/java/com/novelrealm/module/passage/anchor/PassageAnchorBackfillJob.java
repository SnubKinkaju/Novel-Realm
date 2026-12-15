package com.novelrealm.module.passage.anchor;

import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.novelrealm.module.passage.annotation.PassageAnchorService;
import com.novelrealm.module.passage.annotation.PassageAnchorService.ChapterAnchors;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;
import com.novelrealm.module.passage.annotation.PassageAnnotationKind;
import com.novelrealm.module.passage.annotation.PassageAnnotationRepository;
import com.novelrealm.module.passage.annotation.PassageProperties;

/**
 * Fills the neighbours of every annotation written before the anchors kept them, reactions, comments, quotes and
 * highlights, and the excerpt of the comments, from the text of their chapter: SQL cannot split a chapter into blocks
 * exactly as the API does, and once the text leaves the server nothing can fill them. Each row is first resolved on
 * the current text, as the reader shows it, a quote over several blocks by its whole range, so that it takes the
 * neighbours of the block it stands on today; the row keeps its index and hash. A row whose block is gone keeps nothing.
 *
 * <p>It runs at every start while {@code novelrealm.passage.backfill-anchors} is on, one chapter per transaction: a row
 * it filled is not read again, and the update leaves alone a row that got its neighbours meanwhile. A chapter that
 * fails is logged and left for the next start, which never stops the API from starting.
 */
@Component
class PassageAnchorBackfillJob {

    private static final Logger log = LoggerFactory.getLogger(PassageAnchorBackfillJob.class);

    private final PassageAnnotationRepository annotationRepository;
    private final PassageAnchorService anchorService;
    private final TransactionTemplate transactions;
    private final boolean enabled;

    PassageAnchorBackfillJob(
            PassageAnnotationRepository annotationRepository,
            PassageAnchorService anchorService,
            PlatformTransactionManager transactionManager,
            PassageProperties properties) {
        this.annotationRepository = annotationRepository;
        this.anchorService = anchorService;
        this.transactions = new TransactionTemplate(transactionManager);
        this.enabled = properties.backfillAnchors();
    }

    @EventListener(ApplicationReadyEvent.class)
    void backfillAtStart() {
        if (enabled) {
            backfill();
        }
    }

    /** Fills every row that waits for its neighbours, and returns how many it filled. */
    long backfill() {
        long filled = 0;

        for (Long chapterId : annotationRepository.findChaptersAwaitingNeighbours()) {
            filled += backfillChapter(chapterId);
        }

        log.info("Passage anchor backfill: {} annotations filled.", filled);

        return filled;
    }

    private long backfillChapter(Long chapterId) {
        try {
            return Objects.requireNonNullElse(transactions.execute(status -> fillChapter(chapterId)), 0L);
        } catch (RuntimeException failure) {
            log.warn("Passage anchor backfill of chapter {} failed, left for the next start.", chapterId, failure);

            return 0;
        }
    }

    private long fillChapter(Long chapterId) {
        ChapterAnchors anchors = anchorService.anchorsOf(chapterId);
        long filled = 0;

        for (PassageAnnotationEntity row : annotationRepository.findAwaitingNeighbours(chapterId)) {
            Optional<Anchor> current = anchors.currentAnchorOf(row);

            if (current.isPresent()) {
                filled += fill(row, current.get(), anchors);
            }
        }

        return filled;
    }

    /** A block with no neighbour leaves a row that keeps no excerpt as it is: only a comment keeps one. */
    private long fill(PassageAnnotationEntity row, Anchor current, ChapterAnchors anchors) {
        @Nullable String excerpt =
                row.getKind() == PassageAnnotationKind.COMMENT ? anchors.excerptAt(current.blockIndex()) : null;

        if (current.prevHash() == null && current.nextHash() == null && excerpt == null) {
            return 0;
        }

        return annotationRepository.fillNeighbours(row.getId(), current.prevHash(), current.nextHash(), excerpt);
    }
}
