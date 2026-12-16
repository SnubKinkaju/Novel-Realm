package com.novelrealm.module.sync.change;

import org.jspecify.annotations.Nullable;

/**
 * A batch deleted a category of a member, or merged it into their category of the same name, published inside its
 * transaction, so that what the community hangs on it follows.
 *
 * @param categoryId the category that went
 * @param keptId     the category it was merged into, null when the member deleted it
 */
public record CategoryRetiredEvent(long userId, long categoryId, @Nullable Long keptId) {}
