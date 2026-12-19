package com.novelrealm.module.messaging.delivery;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.ResourceBundle;

import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.messaging.composition.MessageKind;

@Service
public class MessagingPushService {

    public static final String CHANNEL = "direct_messages";

    private final JdbcClient jdbc;
    private final UserDirectoryService directory;

    MessagingPushService(JdbcClient jdbc, UserDirectoryService directory) {
        this.jdbc = jdbc;
        this.directory = directory;
    }

    /** Mute or access settings may change between commit and push delivery. Recheck before sending a preview. */
    @Transactional(readOnly = true)
    public Optional<Map<String, String>> payload(DirectPushEvent event) {
        return jdbc.sql("""
                SELECT m.sender_id, m.kind, m.body, coalesce(s.push_previews, true) AS previews
                FROM dm_message m JOIN dm_member r ON r.conversation_id = m.conversation_id AND r.user_id = :recipient
                JOIN users sender ON sender.id = m.sender_id AND sender.deleted_at IS NULL
                JOIN users recipient ON recipient.id = r.user_id AND recipient.deleted_at IS NULL
                LEFT JOIN dm_settings s ON s.user_id = r.user_id
                WHERE m.id = :message AND m.conversation_id = :conversation AND m.sender_id <> r.user_id
                    AND NOT r.muted AND r.state <> 'DECLINED' AND r.read_id < m.id AND m.removed_at IS NULL
                    AND NOT social_blocked(r.user_id, m.sender_id)
                    AND NOT EXISTS (SELECT 1 FROM dm_hidden h WHERE h.message_id = m.id AND h.user_id = r.user_id)
                """).param("recipient", event.recipientId()).param("message", event.messageId()).param("conversation", event.conversationId())
                .query(PushRow.class).optional().map(row -> Map.of(
                        "payloadType", "DIRECT_MESSAGE", "channel", CHANNEL, "recipientId", Long.toString(event.recipientId()),
                        "conversationId", Long.toString(event.conversationId()), "messageId", Long.toString(event.messageId()),
                        "senderId", Long.toString(row.senderId()), "senderName", directory.requireCard(row.senderId()).pseudo(),
                        "preview", row.preview(), "previewKind", row.previewKind(), "groupKey", "dm:" + event.conversationId()));
    }

    record PushRow(long senderId, MessageKind kind, @Nullable String body, boolean previews) {
        private static final ResourceBundle LABELS = ResourceBundle.getBundle("i18n.messaging.push", Locale.ROOT);

        String preview() {
            if (!previews || kind != MessageKind.TEXT) {
                return LABELS.getString(previews ? kind.name() : "HIDDEN");
            }

            String text = body == null ? "" : body.replaceAll("\\s+", " ").strip();
            int end = text.offsetByCodePoints(0, Math.min(120, text.codePointCount(0, text.length())));

            return text.substring(0, end);
        }

        String previewKind() {
            if (!previews) {
                return "HIDDEN";
            }

            return kind.name();
        }
    }
}
