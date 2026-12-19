package com.novelrealm.module.social.moderation;

import java.util.function.Function;

import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.SimplePropertyRowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.social.access.SocialAccessService;
import com.novelrealm.module.social.access.SocialErrorKind;
import com.novelrealm.module.social.follow.MemberBlockedEvent;
import com.novelrealm.module.social.member.MemberSummaryResponse;
import com.novelrealm.platform.web.CursorPageResponse;

@Service
@Transactional
class MemberSafetyService {

    enum RestrictionKind { BLOCK, MUTE }

    // The mapper query(SocialReportResponse.class) uses, typed without the null of a single column.
    private static final RowMapper<SocialReportResponse> REPORTS =
            new SimplePropertyRowMapper<>(SocialReportResponse.class);

    private final JdbcClient jdbc;
    private final SocialAccessService access;

    private final ApplicationEventPublisher events;

    MemberSafetyService(JdbcClient jdbc, SocialAccessService access, ApplicationEventPublisher events) {
        this.events = events;
        this.jdbc = jdbc;
        this.access = access;
    }

    void restrict(String email, long member, RestrictionKind kind, boolean enabled) {
        long viewer = access.viewer(email);
        access.lockOther(viewer, member);

        if (!enabled) {
            jdbc.sql("DELETE FROM social_restriction WHERE owner_id = ? AND member_id = ? AND kind = ?")
                    .params(viewer, member, kind.name()).update();
            return;
        }

        jdbc.sql("INSERT INTO social_restriction(owner_id, member_id, kind) VALUES (?, ?, ?) ON CONFLICT DO NOTHING")
                .params(viewer, member, kind.name()).update();

        if (kind == RestrictionKind.BLOCK) {
            jdbc.sql("""
                    DELETE FROM social_follow WHERE (follower_id = ? AND followed_id = ?) OR (follower_id = ? AND followed_id = ?)
                    """).params(viewer, member, member, viewer).update();
            events.publishEvent(new MemberBlockedEvent(viewer, member));
        }
    }

    void reportMember(String email, long member, SocialReportRequest request) {
        long viewer = access.viewer(email);
        access.lockOther(viewer, member);
        jdbc.sql("""
                INSERT INTO social_report(reporter_id, member_id, kind, reason_code, reason) VALUES (?, ?, 'MEMBER', ?, ?)
                ON CONFLICT DO NOTHING
                """).param(viewer).param(member).param(code(request)).param(describe(request)).update();
    }

    void reportPost(String email, long post, SocialReportRequest request) {
        long viewer = access.viewer(email);
        long author = jdbc.sql("SELECT author_id FROM social_post WHERE id = ?").param(post)
                .query(Long.class).optional().orElseThrow(SocialAccessService::unavailable);
        lockReportedAuthor(viewer, author);
        boolean postExists = jdbc.sql("SELECT id FROM social_post WHERE id = ? AND deleted_at IS NULL FOR KEY SHARE").param(post)
                .query(Long.class).optional().isPresent();

        if (!postExists) {
            throw SocialAccessService.unavailable();
        }

        jdbc.sql("""
                INSERT INTO social_report(reporter_id, member_id, post_id, kind, reason_code, reason)
                SELECT ?, author_id, id, 'POST', ?, ? FROM social_post WHERE id = ? ON CONFLICT DO NOTHING
                """).param(viewer).param(code(request)).param(describe(request)).param(post).update();
    }

    /**
     * A reader reports a reply they can read, someone else's, once; the report keeps its post for the moderator. The
     * reply is read under its post, so a reader shut out of the post's author is shut out of its replies too.
     */
    void reportReply(String email, long post, long reply, SocialReportRequest request) {
        long viewer = access.viewer(email);
        ReplyAuthors authors = jdbc.sql("""
                SELECT r.author_id AS reply_author, p.author_id AS post_author
                FROM social_reply r JOIN social_post p ON p.id = r.post_id WHERE r.id = ? AND r.post_id = ?
                """).params(reply, post).query(ReplyAuthors.class).optional().orElseThrow(SocialAccessService::unavailable);
        lockReportedAuthor(viewer, authors.replyAuthor());
        access.requireReadable(viewer, authors.postAuthor());
        // Take the post before the reply, in the same order as the last reply's deletion.
        boolean postExists = jdbc.sql("SELECT id FROM social_post WHERE id = ? FOR KEY SHARE").param(post)
                .query(Long.class).optional().isPresent();
        boolean replyExists = postExists && jdbc.sql("SELECT id FROM social_reply WHERE id = ? FOR KEY SHARE").param(reply)
                .query(Long.class).optional().isPresent();

        if (!replyExists) {
            throw SocialAccessService.unavailable();
        }

        jdbc.sql("""
                INSERT INTO social_report(reporter_id, member_id, post_id, reply_id, kind, reason_code, reason)
                SELECT ?, author_id, post_id, id, 'REPLY', ?, ? FROM social_reply WHERE id = ? ON CONFLICT DO NOTHING
                """).param(viewer).param(code(request)).param(describe(request)).param(reply).update();
    }

    private void lockReportedAuthor(long viewer, long author) {
        if (viewer == author) {
            throw SocialAccessService.invalid(SocialErrorKind.SELF_TARGET);
        }

        access.lockAuthor(viewer, author);
        access.requireReadable(viewer, author);
    }

    /** The members the viewer blocked, as they are listed elsewhere: a block removed the follows of both sides. */
    @Transactional(readOnly = true)
    CursorPageResponse<MemberSummaryResponse> blocked(String email, @Nullable String cursor, int limit) {
        long viewer = access.viewer(email);
        int offset = CursorPageResponse.offset(cursor);
        var rows = jdbc.sql("""
                SELECT u.id, u.pseudo, u.avatar_url, NULL AS bio, 'NONE' AS relation, false AS follows_you,
                    coalesce(p.private_profile, false) AS private_profile
                FROM social_restriction b JOIN users u ON u.id = b.member_id
                LEFT JOIN social_preference p ON p.user_id = u.id
                WHERE b.owner_id = :viewer AND b.kind = 'BLOCK' AND u.deleted_at IS NULL
                ORDER BY b.created_at DESC, u.id DESC OFFSET :offset LIMIT :limit
                """).param("viewer", viewer).param("offset", offset).param("limit", CursorPageResponse.limit(limit) + 1)
                .query((r, i) -> MemberSummaryResponse.from(r)).list();

        return CursorPageResponse.fromOffset(rows, limit, offset);
    }

    @Transactional(readOnly = true)
    CursorPageResponse<SocialReportResponse> unresolved(@Nullable String cursor, int limit) {
        var rows = jdbc.sql("""
                SELECT id, reporter_id, member_id, kind, post_id, reply_id, reason_code, reason, created_at FROM social_report
                WHERE reviewed_at IS NULL AND id < ? ORDER BY id DESC LIMIT ?
                """).params(CursorPageResponse.before(cursor), CursorPageResponse.limit(limit) + 1).query(REPORTS).list();

        return CursorPageResponse.from(rows, limit, Function.identity(), row -> Long.toString(row.id()));
    }

    private static @Nullable String code(SocialReportRequest request) {
        return request.reasonCode() == null ? null : request.reasonCode().name();
    }

    /** A report without a reason must say what is wrong in words. */
    private static @Nullable String describe(SocialReportRequest request) {
        if (request.reasonCode() == null && request.words() == null) {
            throw SocialAccessService.invalid(SocialErrorKind.REPORT_REASON_REQUIRED);
        }

        return request.words();
    }

    void review(long report) {
        int changed = jdbc.sql("UPDATE social_report SET reviewed_at = coalesce(reviewed_at, now()) WHERE id = ?").param(report).update();

        if (changed == 0) {
            throw SocialAccessService.unavailable();
        }
    }

    private record ReplyAuthors(long replyAuthor, long postAuthor) {}
}
