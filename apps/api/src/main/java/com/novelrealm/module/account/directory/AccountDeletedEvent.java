package com.novelrealm.module.account.directory;

/**
 * The author remains after sign-in and profile data have been erased. Each module clears the member's private
 * state in the same transaction. Streams close only after the deletion commits.
 */
public record AccountDeletedEvent(Long userId) {
}
