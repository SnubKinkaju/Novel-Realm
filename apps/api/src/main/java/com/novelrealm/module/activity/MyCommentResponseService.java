package com.novelrealm.module.activity;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.catalog.chapter.ChapterResponse;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.novel.NovelResponse;

/**
 * Places the messages of a page of the feed in their novel and chapter, in one batch per kind, and quotes the passage
 * a passage comment hangs on: without it, the message reads out of context. The texts load only for the chapters of the
 * page, and each anchor resolves on the current text, as the reader does, to survive a new ingestion.
 */
@Service
class MyCommentResponseService {

    /** Enough to recognise the paragraph, not to read it again. */
    private static final int EXCERPT_LENGTH = 160;
    private static final String ELLIPSIS = "…";

    private final ChapterCatalogService chapterCatalog;
    private final NovelCatalogService novelCatalog;

    MyCommentResponseService(ChapterCatalogService chapterCatalog, NovelCatalogService novelCatalog) {
        this.chapterCatalog = chapterCatalog;
        this.novelCatalog = novelCatalog;
    }

    /** The responses of these messages, in their order; a message whose chapter is gone meanwhile is left out. */
    List<MyCommentResponse> describe(List<AuthoredCommentProjection> comments) {
        Map<Long, ChapterResponse> chapters = chapterCatalog.chaptersByIds(
                comments.stream().map(AuthoredCommentProjection::chapterId).collect(Collectors.toSet()));
        Map<Long, NovelResponse> novels = novelCatalog.novelsByIds(
                chapters.values().stream().map(ChapterResponse::novelId).collect(Collectors.toSet()));
        Places places = new Places(chapters, novels, blocksOfPassageChapters(comments));

        return comments.stream()
                .filter(comment -> places.contain(comment.chapterId()))
                .map(places::describe)
                .toList();
    }

    private Map<Long, List<String>> blocksOfPassageChapters(List<AuthoredCommentProjection> comments) {
        List<Long> chapterIds = comments.stream()
                .filter(AuthoredCommentProjection::onPassage)
                .map(AuthoredCommentProjection::chapterId)
                .distinct()
                .toList();
        if (chapterIds.isEmpty()) {
            return Map.of();
        }

        return chapterCatalog.contentsByIds(chapterIds).entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey, content -> ChapterCatalogService.splitBlocks(content.getValue())));
    }

    private static String excerptOf(@Nullable String block) {
        String cleaned = Objects.requireNonNullElse(block, "").strip();

        if (cleaned.length() <= EXCERPT_LENGTH) {
            return cleaned;
        }

        return cleaned.substring(0, EXCERPT_LENGTH - ELLIPSIS.length()) + ELLIPSIS;
    }

    private record Places(
            Map<Long, ChapterResponse> chapters, Map<Long, NovelResponse> novels, Map<Long, List<String>> blocks) {

        boolean contain(Long chapterId) {
            ChapterResponse chapter = chapters.get(chapterId);

            return chapter != null && novels.containsKey(chapter.novelId());
        }

        MyCommentResponse describe(AuthoredCommentProjection comment) {
            ChapterResponse chapter = Objects.requireNonNull(chapters.get(comment.chapterId()));
            NovelResponse novel = Objects.requireNonNull(novels.get(chapter.novelId()));
            List<String> chapterBlocks = blocks.get(comment.chapterId());
            Integer blockIndex = resolvedBlockIndex(comment, chapterBlocks);
            String excerpt = chapterBlocks == null || blockIndex == null
                    ? null
                    : excerptOf(chapterBlocks.get(blockIndex));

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
                    blockIndex,
                    excerpt,
                    comment.createdAt());
        }

        /** Where the passage stands in the current text, or null for a chapter comment or a passage gone. */
        private static @Nullable Integer resolvedBlockIndex(
                AuthoredCommentProjection comment, @Nullable List<String> chapterBlocks) {
            Integer storedIndex = comment.storedBlockIndex();

            if (!comment.onPassage() || chapterBlocks == null || storedIndex == null) {
                return null;
            }

            int index = ChapterCatalogService
                    .resolveBlock(chapterBlocks, storedIndex, comment.storedTextHash())
                    .blockIndex();
            return index < 0 ? null : index;
        }
    }
}
