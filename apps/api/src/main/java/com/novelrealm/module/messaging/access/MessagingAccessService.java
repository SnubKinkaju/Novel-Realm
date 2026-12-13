package com.novelrealm.module.messaging.access;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.platform.web.ApiException;

@Service
public class MessagingAccessService {

    private static final String PARTICIPANTS = """
            SELECT c.id, m.user_id AS viewer, p.user_id AS peer, c.first_sender, m.state, p.state AS peer_state
            FROM dm_member m JOIN dm_conversation c ON c.id = m.conversation_id
            JOIN dm_member p ON p.conversation_id = c.id AND p.user_id <> m.user_id
            WHERE c.kind = 'DIRECT' AND c.id = ? AND m.user_id = ? AND m.state <> 'DECLINED'
                AND NOT social_blocked(m.user_id, p.user_id)
            """;

    private final JdbcClient jdbc;
    private final UserDirectoryService directory;

    public MessagingAccessService(JdbcClient jdbc, UserDirectoryService directory) {
        this.jdbc = jdbc;
        this.directory = directory;
    }

    public long viewer(String email) {
        return directory.requireIdByEmail(email);
    }

    public void lockPair(long viewer, long peer) {
        if (viewer == peer) {
            throw invalid(MessagingErrorKind.MESSAGE_SELF_TARGET);
        }

        directory.lockWriter(Math.min(viewer, peer));
        directory.lockWriter(Math.max(viewer, peer));

        if (jdbc.sql("SELECT social_blocked(?, ?)").params(viewer, peer).query(Boolean.class).single()) {
            throw unavailable();
        }

        directory.requireCard(peer);
    }

    public boolean visible(long viewer, long conversation) {
        return jdbc.sql("SELECT EXISTS (" + PARTICIPANTS + ")").params(conversation, viewer).query(Boolean.class).single();
    }

    public ConversationAccessProjection require(long viewer, long conversation) {
        return jdbc.sql(PARTICIPANTS).params(conversation, viewer).query(ConversationAccessProjection.class)
                .optional().orElseThrow(MessagingAccessService::unavailable);
    }

    public ConversationAccessProjection lock(long viewer, long conversation) {
        var current = require(viewer, conversation);
        lockPair(viewer, current.peer());

        return require(viewer, conversation);
    }

    public void requireAccepted(ConversationAccessProjection context) {
        if (!context.accepted()) {
            throw conflict(MessagingErrorKind.REQUEST_NOT_ACCEPTED);
        }
    }

    public static ApiException unavailable() {
        return new ApiException(MessagingErrorKind.CONVERSATION_UNAVAILABLE);
    }

    public static ApiException invalid(MessagingErrorKind code) {
        return new ApiException(code);
    }

    public static ApiException conflict(MessagingErrorKind code) {
        return new ApiException(code);
    }
}
