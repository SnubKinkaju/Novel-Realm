package com.novelrealm.module.social.moderation;

import java.util.function.Function;

import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.social.access.SocialAccessService;
import com.novelrealm.platform.web.CursorPageResponse;

@Service
@Transactional
class MemberSafetyService {

    enum RestrictionKind { BLOCK, MUTE }

    private final JdbcClient jdbc;
    private final SocialAccessService access;

    MemberSafetyService(JdbcClient jdbc, SocialAccessService access) {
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
        }
    }

    void reportMember(String email, long member, SocialReportRequest request) {
        long viewer = access.viewer(email);
        access.lockOther(viewer, member);
        jdbc.sql("""
                INSERT INTO social_report(reporter_id, member_id, kind, reason_code, reason) VALUES (?, ?, 'MEMBER', ?, ?)
                ON CONFLICT DO NOTHING
                """).params(viewer, member, code(request), describe(request)).update();
    }

    void reportPost(String email, long post, SocialReportRequest request) {
        long viewer = access.viewer(email);
        long author = jdbc.sql("SELECT author_id FROM social_post WHERE id = ?").param(post)
                .query(Long.class).optional().orElseThrow(SocialAccessService::unavailable);
        access.lockOther(viewer, author);
        access.requireReadable(viewer, author);
        jdbc.sql("SELECT id FROM social_post WHERE id = ? FOR KEY SHARE").param(post)
                .query(Long.class).optional().orElseThrow(SocialAccessService::unavailable);
        jdbc.sql("""
                INSERT INTO social_report(reporter_id, member_id, post_id, kind, reason_code, reason)
                SELECT ?, author_id, id, 'POST', ?, ? FROM social_post WHERE id = ? ON CONFLICT DO NOTHING
                """).params(viewer, code(request), describe(request), post).update();
    }

    @Transactional(readOnly = true)
    CursorPageResponse<SocialReportResponse> unresolved(@Nullable String cursor, int limit) {
        var rows = jdbc.sql("""
                SELECT id, reporter_id, member_id, kind, post_id, reason_code, reason, created_at FROM social_report
                WHERE reviewed_at IS NULL AND id < ? ORDER BY id DESC LIMIT ?
                """).params(CursorPageResponse.before(cursor), CursorPageResponse.limit(limit) + 1).query(SocialReportResponse.class).list();

        return CursorPageResponse.from(rows, limit, Function.identity(), row -> Long.toString(row.id()));
    }

    private static @Nullable String code(SocialReportRequest request) {
        return request.reasonCode() == null ? null : request.reasonCode().name();
    }

    /** A report without a reason must say what is wrong in words. */
    private static @Nullable String describe(SocialReportRequest request) {
        if (request.reasonCode() == null && request.words() == null) {
            throw SocialAccessService.invalid("Renseignez le motif du signalement.");
        }

        return request.words();
    }

    void review(long report) {
        int changed = jdbc.sql("UPDATE social_report SET reviewed_at = coalesce(reviewed_at, now()) WHERE id = ?").param(report).update();

        if (changed == 0) {
            throw SocialAccessService.unavailable();
        }
    }
}
