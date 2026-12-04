package com.novelrealm.module.library.entry;

import jakarta.validation.constraints.NotNull;

import org.jspecify.annotations.Nullable;

/** A novel to add to the library; without a status, it starts as {@link ReadingStatus#PLAN_TO_READ}. */
public record AddLibraryEntryRequest(
        @NotNull(message = "L'id du roman est obligatoire")
        Long novelId,

        @Nullable ReadingStatus status
) {}
