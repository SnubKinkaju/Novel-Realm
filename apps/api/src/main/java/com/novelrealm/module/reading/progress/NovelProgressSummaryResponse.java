package com.novelrealm.module.reading.progress;

/** The chapters of a novel and how many the reader has read: the client derives the remaining ones. */
public record NovelProgressSummaryResponse(
        Long novelId,
        long totalChapters,
        long readChapters
) {}
