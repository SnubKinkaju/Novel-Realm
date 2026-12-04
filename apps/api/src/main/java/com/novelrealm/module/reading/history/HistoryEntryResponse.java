package com.novelrealm.module.reading.history;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.catalog.chapter.ChapterResponse;
import com.novelrealm.module.catalog.novel.NovelResponse;
import com.novelrealm.module.reading.progress.ChapterProgressResponse;

/**
 * A chapter the reader opened, read or only started, with what displays it and resumes it: the novel, the number and
 * title of the chapter, the scroll position in percent and the time of the last reading.
 */
record HistoryEntryResponse(
        Long chapterId,
        Integer chapterNumber,
        String chapterTitle,
        Long novelId,
        String novelTitle,
        @Nullable String novelCoverImageUrl,
        boolean read,
        int scrollPosition,
        Instant readAt
) {

    static HistoryEntryResponse from(ChapterProgressResponse progress, ChapterResponse chapter, NovelResponse novel) {
        return new HistoryEntryResponse(
                chapter.id(),
                chapter.chapterNumber(),
                chapter.title(),
                novel.id(),
                novel.title(),
                novel.coverImageUrl(),
                progress.read(),
                progress.scrollPosition(),
                progress.readAt());
    }
}
