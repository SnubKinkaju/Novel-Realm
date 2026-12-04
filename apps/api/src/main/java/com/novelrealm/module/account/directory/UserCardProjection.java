package com.novelrealm.module.account.directory;

/** The public face of a user that other modules show beside what the user wrote: never the email. */
public record UserCardProjection(Long id, String pseudo, String avatarUrl) {
}
