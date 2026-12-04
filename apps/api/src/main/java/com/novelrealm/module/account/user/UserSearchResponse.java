package com.novelrealm.module.account.user;

/** A suggestion of the mention autocompletion: only what a comment already shows publicly, never the email. */
record UserSearchResponse(Long id, String pseudo, String avatarUrl) {

    static UserSearchResponse from(UserEntity user) {
        return new UserSearchResponse(user.getId(), user.getPseudo(), user.getAvatarUrl());
    }
}
