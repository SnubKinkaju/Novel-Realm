package com.novelrealm.module.discussion.message;

/**
 * A message just posted in a discussion, which its mentions are attached to and which the reply and mention events
 * carry to the notifications.
 *
 * @param blockIndex the passage as the reader displayed it when posting; null for a message under a chapter
 */
public record MessagePostedEvent(
        SourceKind kind,
        Long messageId,
        Long authorId,
        Long chapterId,
        Integer blockIndex,
        String body
) {}
