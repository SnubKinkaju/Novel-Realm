package com.novelrealm.module.catalog.novel;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

/**
 * What a source announces of the chapters of a novel. When it has not moved since the last sync, nothing changed at
 * the source, and no chapter needs to be requested.
 *
 * @param chapterCount  the number of chapters, null for a novel stored before it had a source
 * @param latestNumber  the number of the latest chapter
 * @param lastChapterAt when the latest chapter came out
 */
public record SourceFreshnessProjection(Integer chapterCount, BigDecimal latestNumber, Instant lastChapterAt) {

    /** Whether both announce the same chapters: 23 and 23.0 are the same number. */
    public boolean sameAs(SourceFreshnessProjection other) {
        return Objects.equals(chapterCount, other.chapterCount)
                && sameNumber(latestNumber, other.latestNumber)
                && Objects.equals(lastChapterAt, other.lastChapterAt);
    }

    private static boolean sameNumber(BigDecimal first, BigDecimal second) {
        if (first == null || second == null) {
            return first == second;
        }

        return first.compareTo(second) == 0;
    }
}
