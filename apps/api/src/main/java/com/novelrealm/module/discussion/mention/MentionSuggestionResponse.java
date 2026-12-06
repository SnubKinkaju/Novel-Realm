package com.novelrealm.module.discussion.mention;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.account.directory.UserCardProjection;

public record MentionSuggestionResponse(
        Long id,
        String pseudo,
        @Nullable String avatarUrl,
        @Nullable ConversationRole role
) {

    static MentionSuggestionResponse from(UserCardProjection card, @Nullable ConversationRole role) {
        return new MentionSuggestionResponse(card.id(), card.pseudo(), card.avatarUrl(), role);
    }
}
