package com.novelrealm.module.activity;

import java.time.Instant;

/**
 * One of the messages of the signed-in user, in the feed that merges the messages under chapters and on passages by
 * date. {@code kind} tells which, for the link and for the route that deletes it. For a passage comment,
 * {@code blockIndex} is resolved on the current version of the chapter, so that the deep link lands right, and
 * {@code passageExcerpt} quotes the start of the passage; both are null when the passage is gone from the chapter.
 */
record MyCommentResponse(
        Kind kind,
        Long id,
        String body,
        String gifUrl,
        String gifPreviewUrl,
        boolean spoiler,
        boolean reply,
        Long novelId,
        String novelTitle,
        String novelCoverUrl,
        Long chapterId,
        int chapterNumber,
        String chapterTitle,
        Integer blockIndex,
        String passageExcerpt,
        Instant createdAt
) {
    enum Kind {
        CHAPTER,
        PASSAGE,
    }
}
