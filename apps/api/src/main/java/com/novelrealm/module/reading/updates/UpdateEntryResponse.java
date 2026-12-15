package com.novelrealm.module.reading.updates;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

/**
 * A chapter that reached a novel of the library after the reader added it, with what its row shows: the novel, the
 * chapter, whether it is read or bookmarked, how far the reader went into it, and when it was published.
 *
 * @param publishedAt when its source published it, never later than the report that brought it, or that report when
 *                    the source gives no date
 */
record UpdateEntryResponse(
        Long chapterId,
        Integer chapterNumber,
        String chapterTitle,
        Long novelId,
        String novelTitle,
        @Nullable String novelCoverImageUrl,
        boolean read,
        boolean bookmarked,
        int scrollPosition,
        Instant publishedAt
) {
}
