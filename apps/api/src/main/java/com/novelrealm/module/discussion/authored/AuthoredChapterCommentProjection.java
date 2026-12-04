package com.novelrealm.module.discussion.authored;

import java.time.Instant;

/** A comment a reader wrote under a chapter, still visible. */
public record AuthoredChapterCommentProjection(
        Long id,
        String body,
        String gifUrl,
        String gifPreviewUrl,
        boolean reply,
        Long chapterId,
        Instant createdAt
) {}
