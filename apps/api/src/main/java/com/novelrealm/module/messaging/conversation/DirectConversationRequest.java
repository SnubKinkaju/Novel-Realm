package com.novelrealm.module.messaging.conversation;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.jspecify.annotations.Nullable;

public record DirectConversationRequest(@Positive(message = "Choisissez un membre valide.") long memberId) {

    public record PreferencesRequest(@Nullable Boolean muted, @Nullable Boolean pinned, @Nullable Boolean archived) {}
    public record ReceiptRequest(@Positive(message = "Choisissez un message valide.") long messageId) {}
    public record TypingRequest(@NotNull(message = "Précisez le signal de saisie.") Boolean typing) {}
}
