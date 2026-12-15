package com.novelrealm.module.social.membercomments;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.social.membercomments.MemberCommentResponse.MemberCommentKind;
import com.novelrealm.module.social.membercomments.MemberCommentResponse.MemberMentionResponse;
import com.novelrealm.module.social.membercomments.MemberCommentsService.MemberCommentRow;

/**
 * Finishes a page of comments: the passage a passage comment hangs on, and the mentions of the open comments. A
 * passage comment keeps the start of its block when it is written, and the text of no chapter is read for it; one
 * written before is resolved on the current text of its chapter as the reader does, the texts loading only for the
 * chapters of those comments. On a chapter read on its site, which the server holds no text of, it stands where it was
 * written, without an excerpt.
 */
@Service
class MemberCommentPlaceService {

    /** Enough to recognise the paragraph, not to read it again: the length of the excerpt a comment keeps. */
    private static final int EXCERPT_LENGTH = 150;
    private static final String ELLIPSIS = "…";
    private static final long NO_ID = -1;

    private final ChapterCatalogService chapters;
    private final JdbcClient jdbc;

    MemberCommentPlaceService(ChapterCatalogService chapters, JdbcClient jdbc) {
        this.chapters = chapters;
        this.jdbc = jdbc;
    }

    List<MemberCommentResponse> describe(List<MemberCommentRow> rows) {
        Map<Long, List<String>> blocks = blocks(rows);
        Map<String, List<MemberMentionResponse>> mentions = mentions(rows);

        return rows.stream().map(row -> describe(row, blocks.get(row.place().chapterId()),
                mentions.getOrDefault(key(row.kind(), row.id()), List.of()))).toList();
    }

    private static MemberCommentResponse describe(MemberCommentRow row, @Nullable List<String> blocks,
            List<MemberMentionResponse> mentions) {
        var anchor = row.anchor();
        var passage = anchor.kept() ? new Passage(anchor.storedIndex(), anchor.excerpt()) : resolved(row, blocks);
        var content = row.content();
        var place = row.place();
        var standing = row.standing();

        return new MemberCommentResponse(row.id(), row.kind(), place.novelId(), place.novelTitle(), place.coverUrl(),
                place.chapterId(), place.chapterNumber(), place.chapterTitle(), passage.index(),
                content == null ? null : passage.excerpt(),
                content == null ? null : content.body(), content == null ? null : content.gifUrl(),
                content == null ? null : content.gifPreviewUrl(), content == null ? List.of() : mentions,
                standing.reply(), standing.edited(), standing.likes(), standing.replyCount(), standing.createdAt(),
                content == null, standing.spoiler(), anchor.hash(), anchor.prevHash(), anchor.nextHash());
    }

    private Map<Long, List<String>> blocks(List<MemberCommentRow> rows) {
        List<Long> ids = rows.stream().filter(row -> row.kind() == MemberCommentKind.PASSAGE && !row.anchor().kept())
                .map(row -> row.place().chapterId()).distinct().toList();

        if (ids.isEmpty()) {
            return Map.of();
        }

        return chapters.contentsByIds(ids).entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, entry -> ChapterCatalogService.splitBlocks(entry.getValue())));
    }

    private Map<String, List<MemberMentionResponse>> mentions(List<MemberCommentRow> rows) {
        List<Long> chapterIds = openIds(rows, MemberCommentKind.CHAPTER);
        List<Long> passageIds = openIds(rows, MemberCommentKind.PASSAGE);

        if (chapterIds.size() == 1 && passageIds.size() == 1) {
            return Map.of();
        }

        return jdbc.sql("""
                SELECT m.source_kind, m.source_id, m.mentioned_user_id, m.handle, u.pseudo
                FROM comment_mention m JOIN users u ON u.id = m.mentioned_user_id
                WHERE (m.source_kind = 'CHAPTER_COMMENT' AND m.source_id IN (:chapters))
                   OR (m.source_kind = 'PASSAGE_COMMENT' AND m.source_id IN (:passages))
                ORDER BY m.id
                """).param("chapters", chapterIds).param("passages", passageIds)
                .query((row, index) -> Map.entry(
                        key(row.getString("source_kind").startsWith("CHAPTER") ? MemberCommentKind.CHAPTER
                                : MemberCommentKind.PASSAGE, row.getLong("source_id")),
                        new MemberMentionResponse(row.getLong("mentioned_user_id"), row.getString("handle"),
                                row.getString("pseudo"))))
                .list().stream()
                .collect(Collectors.groupingBy(Map.Entry::getKey,
                        Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
    }

    /** The ids of the open comments of a kind, with an id no row has so that the {@code IN} list is never empty. */
    private static List<Long> openIds(List<MemberCommentRow> rows, MemberCommentKind kind) {
        var ids = new ArrayList<Long>();
        ids.add(NO_ID);
        rows.stream().filter(row -> row.kind() == kind && row.content() != null).forEach(row -> ids.add(row.id()));

        return ids;
    }

    private static String key(MemberCommentKind kind, long id) {
        return kind.name() + ":" + id;
    }

    /** Where the passage stands in the current text and its start, or nothing for a chapter comment or a passage gone. */
    private static Passage resolved(MemberCommentRow row, @Nullable List<String> blocks) {
        var anchor = row.anchor();

        if (row.kind() != MemberCommentKind.PASSAGE || blocks == null || anchor.storedIndex() == null
                || anchor.hash() == null) {
            return Passage.NONE;
        }

        if (blocks.isEmpty()) {
            return new Passage(anchor.storedIndex(), null);
        }

        int index = ChapterCatalogService.resolveBlock(blocks, anchor.storedIndex(), anchor.hash()).blockIndex();

        return index < 0 ? Passage.NONE : new Passage(index, excerpt(blocks.get(index)));
    }

    /** The block a passage comment points at and the start of that block, both null on a chapter comment. */
    private record Passage(@Nullable Integer index, @Nullable String excerpt) {

        static final Passage NONE = new Passage(null, null);
    }

    private static String excerpt(String block) {
        String cleaned = Objects.requireNonNullElse(block, "").strip();

        if (cleaned.length() <= EXCERPT_LENGTH) {
            return cleaned;
        }

        return cleaned.substring(0, EXCERPT_LENGTH - ELLIPSIS.length()) + ELLIPSIS;
    }
}
