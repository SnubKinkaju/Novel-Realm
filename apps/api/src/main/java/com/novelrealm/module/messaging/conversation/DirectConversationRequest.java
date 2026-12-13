package com.novelrealm.module.messaging.conversation;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.jspecify.annotations.Nullable;

public record DirectConversationRequest(@Positive(message = "{INVALID_MESSAGE_MEMBER}") long memberId) {

    public record PreferencesRequest(@Nullable Boolean muted, @Nullable Boolean pinned, @Nullable Boolean archived) {}
    public record ReceiptRequest(@Positive(message = "{INVALID_MESSAGE_ID}") long messageId) {}
    public record TypingRequest(@NotNull(message = "{TYPING_SIGNAL_REQUIRED}") Boolean typing) {}
}
