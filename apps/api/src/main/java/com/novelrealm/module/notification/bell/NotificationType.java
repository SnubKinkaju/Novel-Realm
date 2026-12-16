package com.novelrealm.module.notification.bell;

public enum NotificationType {
    /** Someone replied to a thread of the recipient, or to a message of the recipient in a thread. */
    COMMENT_REPLY,
    /** Someone mentioned the recipient in a message. */
    MENTION,
    /** Emoji and votes for on a message of the recipient, grouped on the message while the line is unread. */
    REACTION,
}
