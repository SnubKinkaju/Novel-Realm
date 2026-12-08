package com.novelrealm.module.notification.bell;

import java.util.List;
import java.util.Optional;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.catalog.chapter.ChaptersAddedEvent;
import com.novelrealm.module.discussion.message.MentionPostedEvent;
import com.novelrealm.module.discussion.message.MessagePostedEvent;
import com.novelrealm.module.discussion.message.ReactionPostedEvent;
import com.novelrealm.module.discussion.message.ReplyPostedEvent;
import com.novelrealm.module.library.entry.LibraryEntryService;

/**
 * Lights the bell when a message is posted or reacted to, and when new chapters come. The listeners run in the
 * transaction of the fact, so that a message never exists without its notifications nor the reverse: an
 * {@code @ApplicationModuleListener}, which runs after the commit in a transaction of its own, would break that. Nobody
 * is notified of their own gesture. Each write takes the lock of the recipient's bell first (see
 * {@link NotificationRepository#lockBellOf}), so that the seqs of a bell commit in their order.
 */
@Component
class NotificationListener {

    private final NotificationRepository notificationRepository;
    private final ChapterCatalogService chapterCatalog;
    private final LibraryEntryService libraryEntries;
    private final ApplicationEventPublisher events;

    NotificationListener(
            NotificationRepository notificationRepository,
            ChapterCatalogService chapterCatalog,
            LibraryEntryService libraryEntries,
            ApplicationEventPublisher events) {
        this.notificationRepository = notificationRepository;
        this.chapterCatalog = chapterCatalog;
        this.libraryEntries = libraryEntries;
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

    /**
     * Groups the reactions on a message in one line while it is unread: a reaction grows it and brings it back to the
     * top; once it is read, the next reaction opens a new one. Either way the devices ring again. A reaction from a
     * member the author hides neither opens, grows nor takes over a group, which the bell would hide by that member.
     */
    @EventListener
    @Transactional
    void onReaction(ReactionPostedEvent event) {
        MessagePostedEvent reactedTo = event.message();
        Long recipientId = reactedTo.authorId();

        if (recipientId.equals(event.reactorId()) || notificationRepository.hides(recipientId, event.reactorId())) {
            return;
        }

        notificationRepository.lockBellOf(recipientId);
        Optional<Long> openGroup = notificationRepository
                .findOpenReactionGroup(recipientId, reactedTo.kind().name(), reactedTo.messageId());
        boolean grown = openGroup.isPresent()
                && notificationRepository.growReactionGroup(openGroup.get(), event.reactorId()) == 1;
        Long groupId = grown ? openGroup.get() : openReactionGroup(event.reactorId(), reactedTo);

        events.publishEvent(new NotificationCreatedEvent(groupId, recipientId, NotificationType.REACTION));
    }

    /**
     * One line per reader of the novel and run, which counts the chapters and opens the first of them. The bells are
     * locked in the order of their users, as every writer takes them, so that two writers never wait for each other.
     */
    @EventListener
    @Transactional
    void onChaptersAdded(ChaptersAddedEvent event) {
        List<Long> readerIds = libraryEntries.readerIdsAwaitingChapters(event.novelId()).stream().sorted().toList();
        readerIds.forEach(notificationRepository::lockBellOf);

        List<NotificationEntity> written = notificationRepository.saveAll(readerIds.stream()
                .map(readerId -> NotificationEntity.newChapters(
                        readerId, event.novelId(), event.firstChapterId(), event.chapterCount()))
                .toList());

        written.forEach(notification -> events.publishEvent(new NotificationCreatedEvent(
                notification.getId(), notification.getUserId(), NotificationType.NEW_CHAPTER)));
    }

    private void notifyOf(NotificationType type, Long recipientId, MessagePostedEvent message) {
        if (recipientId.equals(message.authorId())) {
            return;
        }

        Long novelId = novelOf(message);
        notificationRepository.lockBellOf(recipientId);
        NotificationEntity notification =
                notificationRepository.save(new NotificationEntity(type, recipientId, novelId, message));

        events.publishEvent(new NotificationCreatedEvent(notification.getId(), recipientId, type));
    }

    private Long openReactionGroup(Long reactorId, MessagePostedEvent reactedTo) {
        return notificationRepository.save(NotificationEntity.reaction(reactorId, novelOf(reactedTo), reactedTo))
                .getId();
    }

    private Long novelOf(MessagePostedEvent message) {
        return chapterCatalog.requireChapter(message.chapterId()).novelId();
    }
}
