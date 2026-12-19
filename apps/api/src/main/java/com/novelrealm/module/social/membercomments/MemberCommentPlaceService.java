package com.novelrealm.module.social.membercomments;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import com.novelrealm.module.catalog.locator.LocatorProjection;
import com.novelrealm.module.catalog.locator.LocatorService;
import com.novelrealm.module.social.membercomments.MemberCommentResponse.MemberCommentKind;
import com.novelrealm.module.social.membercomments.MemberCommentResponse.MemberMentionResponse;
import com.novelrealm.module.social.membercomments.MemberCommentsService.MemberCommentRow;

/**
 * Finishes a page of comments: the passage a passage comment hangs on, and the mentions of the open comments. A
 * passage comment stands where it was written, with the start of its block it kept then; the server holds no text of
 * a chapter, so one written before the excerpts were kept has none.
 */
@Service
class MemberCommentPlaceService {

    private static final long NO_ID = -1;

    private final JdbcClient jdbc;
    private final LocatorService locators;

    MemberCommentPlaceService(JdbcClient jdbc, LocatorService locators) {
        this.jdbc = jdbc;
        this.locators = locators;
    }

    List<MemberCommentResponse> describe(List<MemberCommentRow> rows) {
        Map<String, List<MemberMentionResponse>> mentions = mentions(rows);
        LocatorProjection located = locators.locate(rows.stream().map(MemberCommentRow::place).toList(),
                MemberCommentRow.Place::novelId, MemberCommentRow.Place::chapterId);

        return rows.stream().map(row -> describe(row, mentions.getOrDefault(key(row.kind(), row.id()), List.of()),
                located)).toList();
    }

    private static MemberCommentResponse describe(
            MemberCommentRow row, List<MemberMentionResponse> mentions, LocatorProjection located) {
        var anchor = row.anchor();
        var content = row.content();
        var place = row.place();
        var standing = row.standing();

        return new MemberCommentResponse(row.id(), row.kind(), place.novelId(), place.novelTitle(), place.coverUrl(),
                place.chapterId(), place.chapterNumber(), place.chapterTitle(), anchor.storedIndex(),
                content == null ? null : anchor.excerpt(),
                content == null ? null : content.body(), content == null ? null : content.gifUrl(),
                content == null ? null : content.gifPreviewUrl(), content == null ? List.of() : mentions,
                standing.reply(), standing.edited(), standing.likes(), standing.replyCount(), standing.createdAt(),
                content == null, standing.spoiler(), anchor.hash(), anchor.prevHash(), anchor.nextHash(),
                located.novel(place.novelId(), place.chapterId()), located.chapter(place.chapterId()));
    }

    private Map<String, List<MemberMentionResponse>> mentions(List<MemberCommentRow> rows) {
        List<Long> chapterIds = openIds(rows, MemberCommentKind.CHAPTER);
        List<Long> passageIds = openIds(rows, MemberCommentKind.PASSAGE);

        if (chapterIds.size() == 1 && passageIds.size() == 1) {
            return Map.of();
        }

        return jdbc.sql("""
                SELECT m.source_kind, m.source_id, m.mentioned_user_id, m.handle, u.pseudo
                FROM comment_mention m JOIN users u ON u.id = m.mentioned_user_id AND u.deleted_at IS NULL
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
}
