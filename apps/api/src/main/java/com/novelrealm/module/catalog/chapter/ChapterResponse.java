package com.novelrealm.module.catalog.chapter;

/** A chapter without its text, which can be large. */
public record ChapterResponse(Long id, Long novelId, Integer chapterNumber, String title) {

    static ChapterResponse from(ChapterEntity chapter) {
        return new ChapterResponse(chapter.getId(), chapter.getNovelId(), chapter.getChapterNumber(),
                chapter.getTitle());
    }
}
