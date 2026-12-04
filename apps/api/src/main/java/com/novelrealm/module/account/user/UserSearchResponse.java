package com.novelrealm.module.account.user;

import org.jspecify.annotations.Nullable;

/** A suggestion of the mention autocompletion: only what a comment already shows publicly, never the email. */
record UserSearchResponse(Long id, String pseudo, @Nullable String avatarUrl) {

    static UserSearchResponse from(UserEntity user) {
        return new UserSearchResponse(user.getId(), user.getPseudo(), user.getAvatarUrl());
    }
}
