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
 * a passage comment hangs on: without it, the message reads out of context. A passage comment keeps the start of its
 * block when it is written, and the text of no chapter is read for it. One written before is placed as it was: the
 * texts load for its chapter only, and its anchor resolves on the current text, as the reader does. On a chapter read
 * on its site, which the server holds no text of, it stands where it was written, without an excerpt.
 */
@Service
class MyCommentResponseService {

    /** Enough to recognise the paragraph, not to read it again: the length of the excerpt a comment keeps. */
    private static final int EXCERPT_LENGTH = 150;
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
                .filter(AuthoredCommentProjection::needsText)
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

    /** The block a passage comment points at and the start of that block, both null on a chapter comment. */
    private record Passage(@Nullable Integer blockIndex, @Nullable String excerpt) {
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
            Passage passage = comment.needsText()
                    ? resolvedPassage(comment, blocks.get(comment.chapterId()))
                    : new Passage(comment.storedBlockIndex(), comment.storedExcerpt());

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
                    passage.blockIndex(),
                    passage.excerpt(),
                    comment.createdAt(),
                    comment.storedTextHash(),
                    comment.storedPrevHash(),
                    comment.storedNextHash());
        }

        /** Where the passage stands in the current text, and its start, or nothing for a passage gone. */
        private static Passage resolvedPassage(
                AuthoredCommentProjection comment, @Nullable List<String> chapterBlocks) {
            if (chapterBlocks != null && chapterBlocks.isEmpty()) {
                return new Passage(comment.storedBlockIndex(), null);
            }

            Integer blockIndex = resolvedBlockIndex(comment, chapterBlocks);

            return chapterBlocks == null || blockIndex == null
                    ? new Passage(null, null)
                    : new Passage(blockIndex, excerptOf(chapterBlocks.get(blockIndex)));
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
