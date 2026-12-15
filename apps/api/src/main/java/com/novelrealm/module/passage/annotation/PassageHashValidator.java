package com.novelrealm.module.passage.annotation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.novelrealm.module.passage.annotation.PassageAnchorService.ChapterAnchors;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;

/**
 * Checks what the app computes from its own copy of a chapter against the text the server still holds. The two sides
 * must split and hash a chapter identically: once the text leaves the server, an anchor written with another hash
 * would point nowhere. But the app reads a chapter on its site first, whose text may have moved or changed since the
 * server took it, so a difference is never refused: what the app wrote names the text the member read.
 *
 * <p>A difference is logged with the number of its kind since the start. Under {@value #DRIFT_LOG}, the paragraph the
 * app hashed is in the server's text, at another index or between other neighbours: the site moved or edited the text
 * around it. Under {@value #MISMATCH_LOG}, the paragraph is nowhere in the server's text: the two sides split or hash
 * it differently, or the site rewrote it. The purge of the texts waits on that count. A text that differs, a quote or
 * an excerpt, is logged under {@value #DIFFERENCE_LOG}. With {@code novelrealm.passage.verify-hashes} off, nothing is
 * compared.
 */
@Component
public class PassageHashValidator {

    static final String MISMATCH_LOG = "Passage hash mismatch";
    static final String DRIFT_LOG = "Passage anchor drift";
    static final String DIFFERENCE_LOG = "Passage text difference";

    private static final Logger log = LoggerFactory.getLogger(PassageHashValidator.class);

    private final boolean enabled;
    private final AtomicLong mismatches = new AtomicLong();
    private final AtomicLong drifts = new AtomicLong();
    private final AtomicLong differences = new AtomicLong();

    public PassageHashValidator(PassageProperties properties) {
        this.enabled = properties.verifyHashes();
    }

    /**
     * Compares an anchor the app wrote with the server's text of its chapter, which the app may not have read: the
     * hashes that differ there are reported. Nothing is compared without the text.
     */
    void compare(ChapterAnchors anchors, Anchor written) {
        if (!anchors.hasText() || anchors.holds(written)) {
            return;
        }

        int index = written.blockIndex();
        List<String> differing = new ArrayList<>();

        addWhenDifferent(differing, "textHash", anchors.hashAt(index), written.textHash());
        addWhenDifferent(differing, "prevHash", anchors.hashAt(index - 1), written.prevHash());
        addWhenDifferent(differing, "nextHash", anchors.hashAt(index + 1), written.nextHash());
        report(written.chapterId(), index, differing, anchors.holdsHash(written.textHash()));
    }

    /**
     * Compares a selection over several blocks the app wrote with the server's text of its chapter: its first block,
     * then the hashes the app sent of its last block and of the whole range.
     */
    void compareRange(
            ChapterAnchors anchors, Anchor first, int last, @Nullable String endTextHash, @Nullable String rangeHash) {
        compare(anchors, first);

        if (!anchors.hasText()) {
            return;
        }

        if (endTextHash != null && !endTextHash.equals(anchors.hashAt(last))) {
            report(first.chapterId(), last, List.of("endTextHash"), anchors.holdsHash(endTextHash));
        }

        if (rangeHash != null && !rangeHash.equals(anchors.rangeHashOf(first.blockIndex(), last))) {
            int width = last - first.blockIndex() + 1;
            int found = anchors.resolveRange(first.blockIndex(), first.textHash(), width, rangeHash);

            report(first.chapterId(), first.blockIndex(), List.of("rangeHash"), found != ChapterAnchors.DEAD);
        }
    }

    /** Logs a text the app sent that differs from the one the server cut from the chapter. */
    public void compareText(Long chapterId, int blockIndex, String field, String computed, @Nullable String sent) {
        if (enabled && sent != null && !sent.equals(computed)) {
            log.warn("{} #{} on chapter {} block {}: {}", DIFFERENCE_LOG, differences.incrementAndGet(), chapterId,
                    blockIndex, field);
        }
    }

    /** The paragraphs the app hashed since the start of the API that the server's text holds nowhere. */
    public long mismatches() {
        return mismatches.get();
    }

    /** The anchors the app wrote since the start of the API on a text moved or edited around their paragraph. */
    public long drifts() {
        return drifts.get();
    }

    private static void addWhenDifferent(
            List<String> differing, String hashName, @Nullable String here, @Nullable String written) {
        if (!Objects.equals(here, written)) {
            differing.add(hashName);
        }
    }

    /**
     * Logs the hashes the app wrote at this index that are not those of the server's text there: as drift when the
     * server's text holds the paragraph the app hashed, as a mismatch otherwise.
     */
    private void report(Long chapterId, int blockIndex, List<String> differing, boolean heldByTheText) {
        if (!enabled || differing.isEmpty()) {
            return;
        }

        String fields = String.join(", ", differing);

        if (heldByTheText) {
            log.info("{} #{} on chapter {} block {}: {}", DRIFT_LOG, drifts.incrementAndGet(), chapterId, blockIndex,
                    fields);
        } else {
            log.warn("{} #{} on chapter {} block {}: {}", MISMATCH_LOG, mismatches.incrementAndGet(), chapterId,
                    blockIndex, fields);
        }
    }
}
