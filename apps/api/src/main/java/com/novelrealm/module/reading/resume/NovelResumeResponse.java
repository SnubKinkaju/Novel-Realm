package com.novelrealm.module.reading.resume;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

public record NovelResumeResponse(int totalChapters, int readChapters, ResumeMode mode,
        @Nullable ResumeChapter target, @Nullable FinishedChapter lastFinished) {

    public enum ResumeMode { EMPTY, START, RESUME, REREAD }

    public record ResumeChapter(long chapterId, int chapterNumber, int scrollPosition) {}

    public record FinishedChapter(long chapterId, int chapterNumber, Instant finishedAt) {}
}
