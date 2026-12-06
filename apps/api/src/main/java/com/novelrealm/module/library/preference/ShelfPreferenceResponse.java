package com.novelrealm.module.library.preference;

import jakarta.validation.constraints.NotNull;

import org.jspecify.annotations.Nullable;

public record ShelfPreferenceResponse(@NotNull ShelfDestinationType mode, @Nullable Long categoryId) {
    public enum ShelfDestinationType { UNCATEGORIZED, ASK, CATEGORY }
}
