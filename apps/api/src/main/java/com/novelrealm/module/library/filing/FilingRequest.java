package com.novelrealm.module.library.filing;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import org.jspecify.annotations.Nullable;

public record FilingRequest(@Nullable @Valid ShelfPlacementRequest placement, @Nullable String expectedMembershipVersion,
                            @Nullable String expectedShelfVersion) {
    public record ShelfPlacementRequest(@NotNull List<Long> categoryIds, @NotNull List<@NotNull String> newCategoryNames) {}
}
