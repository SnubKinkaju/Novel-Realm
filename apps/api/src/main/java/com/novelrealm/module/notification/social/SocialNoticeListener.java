package com.novelrealm.module.notification.social;

import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import com.novelrealm.module.notification.bell.NotificationService;
import com.novelrealm.module.social.follow.MemberFollowEvent;
import com.novelrealm.module.social.follow.MemberFollowEvent.FollowNoticeKind;

@Component
class SocialNoticeListener {

    private final JdbcClient jdbc;
    private final NotificationService bell;

    SocialNoticeListener(JdbcClient jdbc, NotificationService bell) {
        this.jdbc = jdbc;
        this.bell = bell;
    }

    @EventListener
    void followChanged(MemberFollowEvent event) {
        bell.lockForUser(event.recipientId());

        if (event.kind() == FollowNoticeKind.FOLLOW_REQUEST_ACCEPTED) {
            jdbc.sql("DELETE FROM social_notice WHERE follow_id = ? AND kind = 'FOLLOW_REQUEST'")
                    .param(event.followId()).update();
        }

        jdbc.sql("""
                INSERT INTO social_notice(follow_id, user_id, actor_id, kind)
                SELECT ?, ?, ?, ? WHERE NOT social_hidden(?, ?) ON CONFLICT DO NOTHING
                """).params(event.followId(), event.recipientId(), event.actorId(), event.kind().name(),
                        event.recipientId(), event.actorId()).update();
    }
}
