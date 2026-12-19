package com.novelrealm.module.account.directory;

import org.jspecify.annotations.Nullable;

/** The public face of a user that other modules show beside what the user wrote: never the email. */
public record UserCardProjection(Long id, String pseudo, @Nullable String avatarUrl, boolean deleted) {

    public UserCardProjection(Long id, String pseudo, @Nullable String avatarUrl) {
        this(id, pseudo, avatarUrl, false);
    }
}
