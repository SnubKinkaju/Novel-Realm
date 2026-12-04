package com.novelrealm.module.activity;

import java.time.Instant;

import com.novelrealm.module.discussion.authored.AuthoredChapterCommentProjection;
import com.novelrealm.module.passage.authored.AuthoredPassageCommentProjection;

/**
 * A message of the feed before it is placed in its novel and chapter, whichever table it comes from. A passage comment
 * carries its anchor as stored; a message under a chapter has none.
 */
record AuthoredCommentProjection(
        MyCommentResponse.Kind kind,
        Long id,
        String body,
        String gifUrl,
        String gifPreviewUrl,
        boolean spoiler,
        boolean reply,
        Long chapterId,
        Integer storedBlockIndex,
        String storedTextHash,
        Instant createdAt
) {
    static AuthoredCommentProjection of(AuthoredChapterCommentProjection comment) {
        return new AuthoredCommentProjection(
                MyCommentResponse.Kind.CHAPTER,
                comment.id(),
                comment.body(),
                comment.gifUrl(),
                comment.gifPreviewUrl(),
                false,
                comment.reply(),
                comment.chapterId(),
                null,
                null,
                comment.createdAt());
    }

    static AuthoredCommentProjection of(AuthoredPassageCommentProjection comment) {
        return new AuthoredCommentProjection(
                MyCommentResponse.Kind.PASSAGE,
                comment.id(),
                comment.body(),
                comment.gifUrl(),
                comment.gifPreviewUrl(),
                comment.spoiler(),
                comment.reply(),
                comment.chapterId(),
                comment.blockIndex(),
                comment.textHash(),
                comment.createdAt());
    }

    boolean onPassage() {
        return kind == MyCommentResponse.Kind.PASSAGE;
    }
}
