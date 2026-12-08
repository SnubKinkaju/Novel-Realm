package com.novelrealm.module.passage.authored;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

/**
 * A comment a reader wrote on a passage, with its anchor as stored: {@code blockIndex} and {@code textHash} resolve
 * against the current text of the chapter with {@code ChapterCatalogService.resolveBlock}.
 */
public record AuthoredPassageCommentProjection(
        Long id,
        String body,
        @Nullable String gifUrl,
        @Nullable String gifPreviewUrl,
        boolean spoiler,
        boolean reply,
        Long chapterId,
        int blockIndex,
        String textHash,
        Instant createdAt
) {}
