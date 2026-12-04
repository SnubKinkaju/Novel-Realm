package com.novelrealm.module.reading.favorite;

import java.time.Instant;

import com.novelrealm.module.catalog.chapter.ChapterResponse;

record ChapterFavoriteResponse(
        Long chapterId,
        Long novelId,
        Integer chapterNumber,
        String title,
        Instant favoritedAt
) {

    static ChapterFavoriteResponse from(ChapterFavoriteEntity favorite, ChapterResponse chapter) {
        return new ChapterFavoriteResponse(
                chapter.id(), chapter.novelId(), chapter.chapterNumber(), chapter.title(), favorite.getFavoritedAt());
    }
}
