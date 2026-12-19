package com.novelrealm.module.notification.social;

import java.util.function.Function;

import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.SimplePropertyRowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.locator.LocatorService;
import com.novelrealm.module.notification.bell.NotificationErrorKind;
import com.novelrealm.module.notification.bell.NotificationService;
import com.novelrealm.module.notification.social.SocialInboxResponse.SocialNoticeResponse;
import com.novelrealm.platform.web.ApiException;
import com.novelrealm.platform.web.CursorPageResponse;

@Service
class SocialInboxService {

    private static final String ENTRIES = """
            WITH entries AS (
                SELECT 'bell-' || n.id AS id, n.seq, n.type AS kind, n.is_read, n.updated_at AS created_at, n.actor_id,
                       n.novel_id, n.chapter_id, n.comment_kind, n.comment_id, n.block_index,
                       CASE WHEN """ + NotificationService.OPEN_EXCERPT + """
                        THEN n.excerpt END AS excerpt, n.event_count
                FROM notification n WHERE n.user_id = :viewer AND NOT social_hidden(:viewer, n.actor_id)
                UNION ALL
                SELECT 'social-' || id, seq, kind, is_read, created_at, actor_id, NULL, NULL, NULL, NULL, NULL, NULL, 1
                FROM social_notice WHERE user_id = :viewer AND NOT social_hidden(:viewer, actor_id)
            )
            """;
    private static final RowMapper<SocialNoticeResponse> NOTICES =
            new SimplePropertyRowMapper<>(SocialNoticeResponse.class);

    private final JdbcClient jdbc;
    private final UserDirectoryService directory;
    private final NotificationService bell;
    private final LocatorService locators;

    SocialInboxService(JdbcClient jdbc, UserDirectoryService directory, NotificationService bell, LocatorService locators) {
        this.jdbc = jdbc;
        this.directory = directory;
        this.bell = bell;
        this.locators = locators;
    }

    /**
     * The excerpt is withheld as {@link NotificationService#OPEN_EXCERPT} says; the place stays, so the client can still
     * open the reader at it when the viewer chooses to. A line of the bell is dated by its latest
     * event: a group of reactions grown today reads as today, where its new seq puts it.
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    SocialInboxResponse list(String email, boolean unreadOnly, @Nullable String cursor, int limit) {
        long viewer = directory.requireIdByEmail(email);
        var rows = jdbc.sql(ENTRIES + """
                SELECT e.id, e.seq, e.kind, e.is_read AS read, e.created_at,
                    CASE WHEN u.deleted_at IS NULL THEN e.actor_id END AS actor_id, u.deleted_at IS NOT NULL AS actor_deleted,
                    u.pseudo AS actor_pseudo, u.avatar_url AS actor_avatar_url,
                    e.novel_id, n.title AS novel_title, e.chapter_id, c.chapter_number, e.comment_kind, e.comment_id, e.block_index,
                    e.excerpt, e.event_count, NULL AS novel_ref, NULL AS chapter_ref
                FROM entries e LEFT JOIN users u ON u.id = e.actor_id LEFT JOIN novels n ON n.id = e.novel_id
                LEFT JOIN chapters c ON c.id = e.chapter_id
                WHERE e.seq < :before AND (NOT :unread OR NOT e.is_read) ORDER BY e.seq DESC LIMIT :limit
                """).param("viewer", viewer).param("before", CursorPageResponse.before(cursor)).param("unread", unreadOnly)
                .param("limit", CursorPageResponse.limit(limit) + 1).query(NOTICES).list();
        var page = CursorPageResponse.from(rows, limit, Function.identity(), row -> Long.toString(row.seq()));
        var located = locators.locate(page.items(), SocialNoticeResponse::novelId, SocialNoticeResponse::chapterId);
        long unread = jdbc.sql(ENTRIES + "SELECT count(*) FROM entries WHERE NOT is_read").param("viewer", viewer).query(Long.class).single();

        return new SocialInboxResponse(page.items().stream().map(item -> item.located(located)).toList(), page.nextCursor(),
                unread);
    }

    @Transactional
    void read(String email, String key) {
        if (key.startsWith("bell-")) {
            bell.markRead(email, CursorPageResponse.before(key.substring(5)));

            return;
        }

        if (!key.startsWith("social-")) {
            throw new ApiException(NotificationErrorKind.INVALID_NOTIFICATION_ID);
        }

        long viewer = directory.requireIdByEmail(email);
        bell.lockForUser(viewer);
        int matched = jdbc.sql("UPDATE social_notice SET is_read = true WHERE id = ? AND user_id = ? AND NOT social_hidden(user_id, actor_id)")
                .params(CursorPageResponse.before(key.substring(7)), viewer).update();

        if (matched == 0) {
            throw new ApiException(NotificationErrorKind.NOTIFICATION_UNAVAILABLE);
        }
    }

    @Transactional
    void readAll(String email) {
        bell.markAllRead(email);
        long viewer = directory.requireIdByEmail(email);
        jdbc.sql("UPDATE social_notice SET is_read = true WHERE user_id = ? AND NOT is_read AND NOT social_hidden(user_id, actor_id)")
                .param(viewer).update();
    }
}
