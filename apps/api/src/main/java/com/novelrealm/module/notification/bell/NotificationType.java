package com.novelrealm.module.notification.bell;

public enum NotificationType {
    /** Someone replied to a thread of the recipient. */
    COMMENT_REPLY,
    /** Someone mentioned the recipient in a message. */
    MENTION,
    /** A new chapter of a followed novel: the schema accepts it, nothing creates it yet. */
    NEW_CHAPTER,
}
