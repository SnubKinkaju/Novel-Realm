package com.novelrealm.module.passage.authored;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

/**
 * A comment a reader wrote on a passage, with its anchor as stored: {@code blockIndex} and {@code textHash} name its
 * block as the app wrote it. {@code prevHash} and {@code nextHash} are the hashes of the blocks around it, and
 * {@code excerpt} the start of its block, all three kept when it was written and absent on older comments.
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
        @Nullable String prevHash,
        @Nullable String nextHash,
        @Nullable String excerpt,
        Instant createdAt
) {}
