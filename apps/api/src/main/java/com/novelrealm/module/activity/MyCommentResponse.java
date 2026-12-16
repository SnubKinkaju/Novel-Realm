package com.novelrealm.module.activity;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.catalog.locator.ChapterRefResponse;
import com.novelrealm.module.catalog.locator.NovelRefResponse;

/**
 * One of the messages of the signed-in user, in the feed that merges the messages under chapters and on passages by
 * date. {@code kind} tells which, for the link and for the route that deletes it. For a passage comment,
 * {@code passageExcerpt} quotes the start of the passage, as kept when it was written, and {@code blockIndex} is the
 * index of its block then, a hint the app resolves with {@code textHash}, {@code prevHash} and {@code nextHash}, the
 * hashes of the block and of its neighbours. A comment written before its excerpt was kept is placed on the current
 * version of the chapter instead: both are then null when the passage is gone from the chapter. {@code novelRef} and
 * {@code chapterRef} locate the edition of the chapter and the chapter at their source, null for a chapter without an
 * address there.
 */
record MyCommentResponse(
        Kind kind,
        Long id,
        String body,
        @Nullable String gifUrl,
        @Nullable String gifPreviewUrl,
        boolean spoiler,
        boolean reply,
        Long novelId,
        String novelTitle,
        @Nullable String novelCoverUrl,
        Long chapterId,
        int chapterNumber,
        String chapterTitle,
        @Nullable Integer blockIndex,
        @Nullable String passageExcerpt,
        Instant createdAt,
        @Nullable String textHash,
        @Nullable String prevHash,
        @Nullable String nextHash,
        @Nullable NovelRefResponse novelRef,
        @Nullable ChapterRefResponse chapterRef
) {
    enum Kind {
        CHAPTER,
        PASSAGE,
    }
}
