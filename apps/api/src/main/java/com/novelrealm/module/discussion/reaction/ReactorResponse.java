package com.novelrealm.module.discussion.reaction;

import org.jspecify.annotations.Nullable;

/**
 * One emoji one reader put on a message, for the list of who reacted: the reader by pseudo and avatar, never by email.
 * {@code mine} marks the signed-in reader's own.
 */
public record ReactorResponse(
        String emoji,
        Long userId,
        String pseudo,
        @Nullable String avatarUrl,
        boolean mine
) {}
