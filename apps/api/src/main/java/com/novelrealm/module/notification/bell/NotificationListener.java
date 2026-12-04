package com.novelrealm.module.notification.bell;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.discussion.message.MentionPostedEvent;
import com.novelrealm.module.discussion.message.MessagePostedEvent;
import com.novelrealm.module.discussion.message.ReplyPostedEvent;

/**
 * Lights the bell when a message is posted. The listeners run in the transaction of the message, so that a message
 * never exists without its notifications nor the reverse: an {@code @ApplicationModuleListener}, which runs after the
 * commit in a transaction of its own, would break that. Nobody is notified of their own gesture.
 */
@Component
class NotificationListener {

    private final NotificationRepository notificationRepository;
    private final ChapterCatalogService chapterCatalog;
    private final ApplicationEventPublisher events;

    NotificationListener(
            NotificationRepository notificationRepository,
            ChapterCatalogService chapterCatalog,
            ApplicationEventPublisher events) {
        this.notificationRepository = notificationRepository;
        this.chapterCatalog = chapterCatalog;
        this.events = events;
    }

    @EventListener
    @Transactional
    void onReply(ReplyPostedEvent event) {
        notifyOf(NotificationType.COMMENT_REPLY, event.recipientId(), event.message());
    }

    @EventListener
    @Transactional
    void onMention(MentionPostedEvent event) {
        notifyOf(NotificationType.MENTION, event.recipientId(), event.message());
    }

    private void notifyOf(NotificationType type, Long recipientId, MessagePostedEvent message) {
        if (recipientId.equals(message.authorId())) {
            return;
        }

        Long novelId = chapterCatalog.requireChapter(message.chapterId()).novelId();
        NotificationEntity notification =
                notificationRepository.save(new NotificationEntity(type, recipientId, novelId, message));

        events.publishEvent(new NotificationCreatedEvent(notification.getId(), recipientId, type));
    }
}
