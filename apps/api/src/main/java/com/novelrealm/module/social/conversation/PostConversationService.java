package com.novelrealm.module.social.conversation;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.novelrealm.module.social.access.SocialAccessService;
import com.novelrealm.module.social.feed.SocialFeedService;
import com.novelrealm.module.social.feed.SocialPostResponse;
import com.novelrealm.module.social.feed.SocialPostResponse.SocialActorResponse;
import com.novelrealm.platform.web.CursorPageResponse;

@Service
@Transactional
class PostConversationService {

    private static final String REPLY = """
            SELECT r.id, r.author_id, u.pseudo, u.avatar_url, r.body, r.published_at, u.id = :viewer AS mine
            FROM social_reply r JOIN users u ON u.id = r.author_id
            """;

    private final JdbcClient jdbc;
    private final SocialAccessService access;
    private final SocialFeedService feed;

    PostConversationService(JdbcClient jdbc, SocialAccessService access, SocialFeedService feed) {
        this.jdbc = jdbc;
        this.access = access;
        this.feed = feed;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    CursorPageResponse<SocialReplyResponse> replies(String email, long post, boolean reveal, @Nullable String cursor, int limit) {
        long viewer = access.viewer(email);
        requireOpen(feed.post(viewer, post, reveal));

        var rows = jdbc.sql(REPLY + """
                WHERE r.post_id = :post AND social_can_read(:viewer, u.id) AND r.id < :before ORDER BY r.id DESC LIMIT :limit
                """).param("viewer", viewer).param("post", post).param("before", CursorPageResponse.before(cursor))
                .param("limit", CursorPageResponse.limit(limit) + 1).query(PostConversationService::read).list();

        return CursorPageResponse.from(rows, limit, Function.identity(), row -> Long.toString(row.id()));
    }

    SocialReplyResponse reply(String email, long post, boolean reveal, SocialReplyRequest request) {
        long viewer = access.viewer(email);
        lockPost(viewer, post);
        requireOpen(feed.post(viewer, post, reveal));
        long reply = jdbc.sql("INSERT INTO social_reply(post_id, author_id, body) VALUES (?, ?, ?) RETURNING id")
                .params(post, viewer, request.body().strip()).query(Long.class).single();

        return jdbc.sql(REPLY + " WHERE r.id = :id").param("viewer", viewer).param("id", reply)
                .query(PostConversationService::read).single();
    }

    SocialPostResponse react(String email, long post, boolean add, boolean reveal) {
        long viewer = access.viewer(email);
        lockPost(viewer, post);
        var current = feed.post(viewer, post, reveal);

        if (add) {
            requireOpen(current);
            jdbc.sql("INSERT INTO social_reaction(post_id, user_id) VALUES (?, ?) ON CONFLICT DO NOTHING")
                    .params(post, viewer).update();
        } else {
            jdbc.sql("DELETE FROM social_reaction WHERE post_id = ? AND user_id = ?").params(post, viewer).update();
        }

        return feed.post(viewer, post, reveal);
    }

    private void lockPost(long viewer, long post) {
        long author = jdbc.sql("SELECT author_id FROM social_post WHERE id = ?").param(post)
                .query(Long.class).optional().orElseThrow(SocialAccessService::unavailable);
        access.lockMembers(viewer, author);

        jdbc.sql("SELECT id FROM social_post WHERE id = ? FOR KEY SHARE").param(post)
                .query(Long.class).optional().orElseThrow(SocialAccessService::unavailable);
    }

    private static void requireOpen(SocialPostResponse post) {
        if (post.spoilerHidden()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Révélez cette publication pour ouvrir les échanges.");
        }
    }

    private static SocialReplyResponse read(ResultSet row, int index) throws SQLException {
        var author = new SocialActorResponse(row.getLong("author_id"), row.getString("pseudo"), row.getString("avatar_url"));

        return new SocialReplyResponse(row.getLong("id"), author, row.getString("body"), row.getTimestamp("published_at").toInstant(),
                row.getBoolean("mine"));
    }
}
