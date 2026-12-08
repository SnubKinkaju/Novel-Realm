package com.novelrealm.module.messaging.stream;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

public record MessagingEvent(long recipient, long conversationId, @Nullable Long messageId, EventKind kind, @Nullable Boolean typing) {

    public enum EventKind { MESSAGE, UPDATED, RECEIPT, CONVERSATION, TYPING, REFRESH }

    public record MessagingStreamResponse(@Nullable Long conversationId, @Nullable Long messageId, EventKind kind, @Nullable Boolean typing, @Nullable Instant expiresAt) {}
}
