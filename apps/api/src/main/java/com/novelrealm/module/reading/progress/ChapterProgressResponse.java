package com.novelrealm.module.reading.progress;

import java.time.Instant;

public record ChapterProgressResponse(
        Long chapterId,
        boolean read,
        int scrollPosition,
        Instant readAt
) {

    static ChapterProgressResponse from(ChapterProgressEntity progress) {
        return new ChapterProgressResponse(
                progress.getChapterId(), progress.isRead(), progress.getScrollPosition(), progress.getReadAt());
    }
}
