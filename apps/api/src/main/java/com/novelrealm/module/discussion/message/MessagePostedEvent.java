package com.novelrealm.module.discussion.message;

import org.jspecify.annotations.Nullable;

/**
 * A message of a discussion as the events carry it to the notifications: one just posted, which its mentions are
 * attached to and which the reply and mention events carry, or one a reader reacted to, which a reaction event carries.
 *
 * @param blockIndex the passage as the reader displayed it when posting; null for a message under a chapter
 */
public record MessagePostedEvent(
        SourceKind kind,
        Long messageId,
        Long authorId,
        Long chapterId,
        @Nullable Integer blockIndex,
        String body
) {}
