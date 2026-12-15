package com.novelrealm.module.catalog.edition;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * What the server holds of an edition past the chapters an app holds of it, and what its source showed when it was
 * last checked.
 *
 * @param freshness     what the source showed of the chapters of the edition at its last check
 * @param lastCheckedAt when its chapters were last checked at the source, null until then
 * @param chapters      the chapters numbered after the last one the app holds, in the order of their numbers
 * @param truncated     whether more chapters follow these, which the whole list of the edition gives
 */
public record EditionNewsProjection(
        Long editionId, SourceFreshnessProjection freshness, @Nullable Instant lastCheckedAt,
        List<NewChapter> chapters, boolean truncated) {

    /**
     * A chapter of the edition that the app does not hold, without its text.
     *
     * @param chapterNumber the ordinal the server gave it within its edition
     * @param sourceNumber  the number the source gives it, decimals included, null when the source gave none
     * @param address       its address at the source, null for a chapter stored before the reports
     * @param publishedAt   when the source published it, null when the source does not say
     */
    public record NewChapter(
            Long id, int chapterNumber, @Nullable BigDecimal sourceNumber, String title, @Nullable String address,
            @Nullable Instant publishedAt) {}
}
