package com.novelrealm.module.library.migration;

import java.math.BigDecimal;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.catalog.edition.EditionResponse;

/**
 * What a member read of a novel of their library in the edition they follow it through, for a migration to compare it
 * and to pair its chapters with those of another edition.
 *
 * @param chapterCount the chapters the server holds of the edition
 * @param latestNumber the highest number among them, the source's when it gave one, null when the edition has none
 * @param chapters     the chapters the member opened or bookmarked, in the order of the edition
 */
record LibraryReadingResponse(
        Long novelId,
        EditionResponse edition,
        long chapterCount,
        @Nullable BigDecimal latestNumber,
        List<ReadChapterResponse> chapters) {

    /**
     * A chapter the member opened or bookmarked.
     *
     * @param chapterNumber the ordinal of the chapter within its edition
     * @param sourceNumber  the number its source gives it, null when it gave none
     * @param read          whether the member read it to its end
     * @param bookmarked    whether the member bookmarked it
     */
    record ReadChapterResponse(
            Long id,
            int chapterNumber,
            @Nullable BigDecimal sourceNumber,
            String title,
            boolean read,
            boolean bookmarked) {}
}
