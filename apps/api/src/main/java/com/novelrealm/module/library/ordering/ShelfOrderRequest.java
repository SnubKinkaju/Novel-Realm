package com.novelrealm.module.library.ordering;

import java.util.List;

import jakarta.validation.constraints.NotNull;

public record ShelfOrderRequest(@NotNull String expectedShelfVersion, @NotNull List<Long> categoryIds) {}
