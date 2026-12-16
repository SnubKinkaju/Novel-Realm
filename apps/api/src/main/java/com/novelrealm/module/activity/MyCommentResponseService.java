package com.novelrealm.module.activity;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.novelrealm.module.catalog.chapter.ChapterLookupService;
import com.novelrealm.module.catalog.chapter.ChapterResponse;
import com.novelrealm.module.catalog.locator.LocatorProjection;
import com.novelrealm.module.catalog.locator.LocatorService;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.novel.NovelResponse;

/**
 * Places the messages of a page of the feed in their novel and chapter, in one batch per kind, and quotes the passage
 * a passage comment hangs on: without it, the message reads out of context. A passage comment stands where it was
 * written, with the start of its block it kept then; the server holds no text of a chapter, so one written before the
 * excerpts were kept has none.
 */
@Service
class MyCommentResponseService {

    private final ChapterLookupService chapterCatalog;
    private final NovelCatalogService novelCatalog;
    private final LocatorService locators;

    MyCommentResponseService(
            ChapterLookupService chapterCatalog, NovelCatalogService novelCatalog, LocatorService locators) {
        this.chapterCatalog = chapterCatalog;
        this.novelCatalog = novelCatalog;
        this.locators = locators;
    }

    /** The responses of these messages, in their order; a message whose chapter is gone meanwhile is left out. */
    List<MyCommentResponse> describe(List<AuthoredCommentProjection> comments) {
        Map<Long, ChapterResponse> chapters = chapterCatalog.chaptersByIds(
                comments.stream().map(AuthoredCommentProjection::chapterId).collect(Collectors.toSet()));
        Map<Long, NovelResponse> novels = novelCatalog.novelsByIds(
                chapters.values().stream().map(ChapterResponse::novelId).collect(Collectors.toSet()));
        LocatorProjection located = locators.locate(chapters.values(), ChapterResponse::novelId, ChapterResponse::id);
        Places places = new Places(chapters, novels, located);

        return comments.stream()
                .filter(comment -> places.contain(comment.chapterId()))
                .map(places::describe)
                .toList();
    }

    private record Places(
            Map<Long, ChapterResponse> chapters, Map<Long, NovelResponse> novels, LocatorProjection located) {

        boolean contain(Long chapterId) {
            ChapterResponse chapter = chapters.get(chapterId);

            return chapter != null && novels.containsKey(chapter.novelId());
        }

        MyCommentResponse describe(AuthoredCommentProjection comment) {
            ChapterResponse chapter = Objects.requireNonNull(chapters.get(comment.chapterId()));
            NovelResponse novel = Objects.requireNonNull(novels.get(chapter.novelId()));

            return new MyCommentResponse(
                    comment.kind(),
                    comment.id(),
                    comment.body(),
                    comment.gifUrl(),
                    comment.gifPreviewUrl(),
                    comment.spoiler(),
                    comment.reply(),
                    novel.id(),
                    novel.title(),
                    novel.coverImageUrl(),
                    chapter.id(),
                    chapter.chapterNumber(),
                    chapter.title(),
                    comment.storedBlockIndex(),
                    comment.storedExcerpt(),
                    comment.createdAt(),
                    comment.storedTextHash(),
                    comment.storedPrevHash(),
                    comment.storedNextHash(),
                    located.novel(novel.id(), chapter.id()),
                    located.chapter(chapter.id()));
        }
    }
}
