package com.novelrealm.module.reading.mark;

import java.util.List;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ChapterMarksRequest(@NotNull List<@NotNull @Positive Long> enabledIds,
        @NotNull List<@NotNull @Positive Long> disabledIds) {}
