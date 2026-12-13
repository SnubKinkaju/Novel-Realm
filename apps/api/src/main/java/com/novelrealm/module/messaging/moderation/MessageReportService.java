package com.novelrealm.module.messaging.moderation;

import java.time.Instant;

import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.SimplePropertyRowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.messaging.access.MessagingAccessService;
import com.novelrealm.module.messaging.access.MessagingErrorKind;
import com.novelrealm.module.messaging.sending.MessageWriterService;
import com.novelrealm.platform.web.CursorPageResponse;

@Service
class MessageReportService {

    private static final RowMapper<DirectReportResponse> REPORTS =
            new SimplePropertyRowMapper<>(DirectReportResponse.class);

    private final JdbcClient jdbc;
    private final MessagingAccessService access;
    private final MessageWriterService messages;

    MessageReportService(JdbcClient jdbc, MessagingAccessService access, MessageWriterService messages) {
        this.jdbc = jdbc;
        this.access = access;
        this.messages = messages;
    }

    @Transactional
    void report(long viewer, long conversation, @Nullable Long message, String reason) {
        var context = access.lock(viewer, conversation);

        if (context.firstSender() == null || (message != null && messages.requireMessage(viewer, conversation, message).senderId() == viewer)) {
            throw MessagingAccessService.invalid(MessagingErrorKind.REPORT_TARGET_REQUIRED);
        }

        jdbc.sql("""
                INSERT INTO dm_report(reporter_id, conversation_id, message_id, reason) VALUES (:viewer, :conversation, :message, :reason)
                ON CONFLICT DO NOTHING
                """).param("viewer", viewer).param("conversation", conversation).param("message", message).param("reason", reason.strip()).update();
    }

    CursorPageResponse<DirectReportResponse> unresolved(@Nullable String cursor, int limit) {
        var rows = jdbc.sql("""
                SELECT id, reporter_id, conversation_id, message_id, reason, created_at FROM dm_report
                WHERE reviewed_at IS NULL AND id < ? ORDER BY id DESC LIMIT ?
                """).params(CursorPageResponse.before(cursor), CursorPageResponse.limit(limit) + 1).query(REPORTS).list();

        return CursorPageResponse.from(rows, limit, row -> row, row -> Long.toString(row.id()));
    }

    void review(long report) {
        if (jdbc.sql("UPDATE dm_report SET reviewed_at = coalesce(reviewed_at, now()) WHERE id = ?").param(report).update() == 0) {
            throw MessagingAccessService.unavailable();
        }
    }

    record DirectReportResponse(long id, long reporterId, long conversationId, @Nullable Long messageId, String reason, Instant createdAt) {}
}
