package com.novelrealm.module.account.directory;

/**
 * An account is deleted in the transaction under way. Its rows go with it through the foreign keys; this event is for
 * what the database does not hold, such as the streams the user still has open.
 */
public record AccountDeletedEvent(Long userId) {
}
