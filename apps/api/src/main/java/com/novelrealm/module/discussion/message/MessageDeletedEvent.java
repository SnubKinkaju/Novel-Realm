package com.novelrealm.module.discussion.message;

/** The message whose notifications and their stored excerpts must leave the recipients' inboxes. */
public record MessageDeletedEvent(SourceKind kind, Long messageId) {
}
