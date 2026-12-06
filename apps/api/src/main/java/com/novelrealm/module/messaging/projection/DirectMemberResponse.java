package com.novelrealm.module.messaging.projection;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.account.directory.UserCardProjection;

public record DirectMemberResponse(long id, String pseudo, @Nullable String avatarUrl) {
    public static DirectMemberResponse from(UserCardProjection card) {
        return new DirectMemberResponse(card.id(), card.pseudo(), card.avatarUrl());
    }
}
