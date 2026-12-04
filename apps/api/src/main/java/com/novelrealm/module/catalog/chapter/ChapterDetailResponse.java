package com.novelrealm.module.catalog.chapter;

import java.time.Instant;

/** A chapter with its text, for reading it. */
record ChapterDetailResponse(Long id, Long novelId, Integer chapterNumber, String title, String content,
        Instant createdAt) {

    static ChapterDetailResponse from(ChapterEntity chapter) {
        return new ChapterDetailResponse(chapter.getId(), chapter.getNovelId(), chapter.getChapterNumber(),
                chapter.getTitle(), chapter.getContent(), chapter.getCreatedAt());
    }
}
