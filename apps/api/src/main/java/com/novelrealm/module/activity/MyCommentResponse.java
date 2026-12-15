package com.novelrealm.module.activity;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

/**
 * One of the messages of the signed-in user, in the feed that merges the messages under chapters and on passages by
 * date. {@code kind} tells which, for the link and for the route that deletes it. For a passage comment,
 * {@code passageExcerpt} quotes the start of the passage, as kept when it was written, and {@code blockIndex} is the
 * index of its block then, a hint the app resolves with {@code textHash}, {@code prevHash} and {@code nextHash}, the
 * hashes of the block and of its neighbours. A comment written before its excerpt was kept is placed on the current
 * version of the chapter instead: both are then null when the passage is gone from the chapter.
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
        @Nullable String nextHash
) {
    enum Kind {
        CHAPTER,
        PASSAGE,
    }
}
