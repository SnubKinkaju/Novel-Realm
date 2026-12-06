package com.novelrealm.module.catalog.chapter;

import java.time.Instant;

/** A chapter without its text, which can be large. */
public record ChapterResponse(Long id, Long novelId, Integer chapterNumber, String title, Instant createdAt) {

    static ChapterResponse from(ChapterEntity chapter) {
        return new ChapterResponse(chapter.getId(), chapter.getNovelId(), chapter.getChapterNumber(),
                chapter.getTitle(), chapter.getCreatedAt());
    }
}
