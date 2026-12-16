package com.novelrealm.module.catalog.locator;

import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * The locators of the works and chapters one response names, read together by {@link LocatorService#locate}. A work or
 * a chapter it could not locate has none, and the response carries null in its place.
 */
public final class LocatorProjection {

    public static final LocatorProjection NONE = new LocatorProjection(Map.of(), Map.of());

    private final Map<Long, NovelRefResponse> novels;
    private final Map<Long, ChapterPlace> chapters;

    LocatorProjection(Map<Long, NovelRefResponse> novels, Map<Long, ChapterPlace> chapters) {
        this.novels = novels;
        this.chapters = chapters;
    }

    /** The default edition of the work, after the merges that absorbed it. */
    public @Nullable NovelRefResponse novel(@Nullable Long novelId) {
        return novelId == null ? null : novels.get(novelId);
    }

    /**
     * The edition the chapter belongs to when one is named, since the hashes of its passages belong to the text of that
     * edition; otherwise the default edition of the work.
     */
    public @Nullable NovelRefResponse novel(@Nullable Long novelId, @Nullable Long chapterId) {
        ChapterPlace place = chapterId == null ? null : chapters.get(chapterId);

        return place == null ? novel(novelId) : place.novel();
    }

    public @Nullable ChapterRefResponse chapter(@Nullable Long chapterId) {
        ChapterPlace place = chapterId == null ? null : chapters.get(chapterId);

        return place == null ? null : place.chapter();
    }

    record ChapterPlace(NovelRefResponse novel, ChapterRefResponse chapter) {}
}
