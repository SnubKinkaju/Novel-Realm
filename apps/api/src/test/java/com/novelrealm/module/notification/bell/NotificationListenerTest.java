package com.novelrealm.module.notification.bell;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.context.transaction.TestTransaction;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.catalog.chapter.ChapterResponse;
import com.novelrealm.module.catalog.chapter.ChaptersAddedEvent;
import com.novelrealm.module.discussion.message.MentionPostedEvent;
import com.novelrealm.module.discussion.message.MessagePostedEvent;
import com.novelrealm.module.discussion.message.ReactionPostedEvent;
import com.novelrealm.module.discussion.message.ReplyPostedEvent;
import com.novelrealm.module.discussion.message.SourceKind;
import com.novelrealm.module.library.entry.LibraryEntryService;

@DataJpaTest
@RecordApplicationEvents
@Import({PostgresContainerConfiguration.class, NotificationListener.class})
class NotificationListenerTest {

    private static final long MESSAGE_ID = 77L;
    private static final int BLOCK_INDEX = 12;

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private ApplicationEventPublisher events;

    @Autowired
    private NotificationRepository notifications;

    @Autowired
    private ApplicationEvents published;

    @MockitoBean
    private ChapterCatalogService chapterCatalog;

    @MockitoBean
    private LibraryEntryService libraryEntries;

    private long recipient;
    private long author;
    private long otherReader;
    private long novel;
    private long chapter;

    @BeforeEach
    void seed() {
        recipient = insert("""
                INSERT INTO users (pseudo, email, provider, created_at, updated_at)
                VALUES ('recipient', 'recipient@example.com', 'LOCAL', now(), now()) RETURNING id
                """, Map.of());
        author = insert("""
                INSERT INTO users (pseudo, email, provider, created_at, updated_at)
                VALUES ('author', 'author@example.com', 'LOCAL', now(), now()) RETURNING id
                """, Map.of());
        otherReader = insert("""
                INSERT INTO users (pseudo, email, provider, created_at, updated_at)
                VALUES ('other', 'other@example.com', 'LOCAL', now(), now()) RETURNING id
                """, Map.of());
        novel = insert("""
                INSERT INTO novels (title, author, description, status, created_at, updated_at)
                VALUES ('Novel', 'Author', 'Description', 'ONGOING', now(), now()) RETURNING id
                """, Map.of());
        chapter = insert("""
                INSERT INTO chapters (novel_id, chapter_number, title, content, created_at, updated_at)
                VALUES (:novelId, 1, 'Chapter', 'Text', now(), now()) RETURNING id
                """, Map.of("novelId", novel));
        when(chapterCatalog.requireChapter(chapter)).thenReturn(new ChapterResponse(chapter, novel, 1, "Chapter", java.time.Instant.EPOCH));
    }

    @Test
    void aReplyLightsTheBellInThePublishingTransaction() {
        events.publishEvent(new ReplyPostedEvent(recipient, message("Bien vu")));

        assertThat(notifications.findAll()).singleElement().satisfies(notification -> {
            assertThat(notification.getType()).isEqualTo(NotificationType.COMMENT_REPLY);
            assertThat(notification.getUserId()).isEqualTo(recipient);
            assertThat(notification.getActorId()).isEqualTo(author);
            assertThat(notification.getNovelId()).isEqualTo(novel);
            assertThat(notification.getChapterId()).isEqualTo(chapter);
            assertThat(notification.getCommentKind()).isEqualTo(SourceKind.PASSAGE_COMMENT);
            assertThat(notification.getCommentId()).isEqualTo(MESSAGE_ID);
            assertThat(notification.getBlockIndex()).isEqualTo(BLOCK_INDEX);
            assertThat(notification.getExcerpt()).isEqualTo("Bien vu");
        });

        TestTransaction.flagForRollback();
        TestTransaction.end();
        TestTransaction.start();
        assertThat(notifications.count()).isZero();
    }

    @Test
    void aNotificationWrittenIsAnnouncedForThePush() {
        events.publishEvent(new ReplyPostedEvent(recipient, message("Bien vu")));

        Long notificationId = notifications.findAll().getFirst().getId();
        assertThat(published.stream(NotificationCreatedEvent.class))
                .containsExactly(new NotificationCreatedEvent(notificationId, recipient, NotificationType.COMMENT_REPLY));
    }

    @Test
    void aMentionLightsTheBellOfTheMentionedUser() {
        events.publishEvent(new MentionPostedEvent(recipient, message("")));

        assertThat(notifications.findAll()).singleElement().satisfies(notification -> {
            assertThat(notification.getType()).isEqualTo(NotificationType.MENTION);
            assertThat(notification.getUserId()).isEqualTo(recipient);
            assertThat(notification.getExcerpt()).isEqualTo("GIF");
        });
    }

    @Test
    void nobodyIsNotifiedOfTheirOwnMessage() {
        events.publishEvent(new ReplyPostedEvent(author, message("Je me réponds")));
        events.publishEvent(new MentionPostedEvent(author, message("@author")));

        assertThat(notifications.findAll()).extracting(NotificationEntity::getUserId).doesNotContain(author);
        assertThat(notifications.count()).isZero();
    }

    @Test
    void aReplyToAReplyTellsBothAuthorsOnceEach() {
        events.publishEvent(new ReplyPostedEvent(recipient, message("Bien vu")));
        events.publishEvent(new ReplyPostedEvent(otherReader, message("Bien vu")));

        assertThat(notifications.findAll()).extracting(NotificationEntity::getUserId)
                .containsExactlyInAnyOrder(recipient, otherReader);
    }

    @Test
    void aReactionOpensAGroupOnTheMessageOfItsAuthor() {
        events.publishEvent(new ReactionPostedEvent(author, messageOf(recipient)));

        NotificationEntity group = notifications.findAll().getFirst();
        assertThat(group.getType()).isEqualTo(NotificationType.REACTION);
        assertThat(group.getUserId()).isEqualTo(recipient);
        assertThat(group.getActorId()).isEqualTo(author);
        assertThat(group.getEventCount()).isEqualTo(1);
        assertThat(group.getCommentId()).isEqualTo(MESSAGE_ID);
        assertThat(group.getExcerpt()).isEqualTo("Mon message");
        assertThat(published.stream(NotificationCreatedEvent.class))
                .containsExactly(new NotificationCreatedEvent(group.getId(), recipient, NotificationType.REACTION));
    }

    @Test
    void aReactionWhileTheGroupIsUnreadGrowsItAndRingsAgain() {
        events.publishEvent(new ReactionPostedEvent(author, messageOf(recipient)));
        long firstSeq = notifications.findAll().getFirst().getSeq();

        events.publishEvent(new ReactionPostedEvent(otherReader, messageOf(recipient)));

        NotificationEntity group = notifications.findAll().getFirst();
        assertThat(notifications.count()).isEqualTo(1);
        assertThat(group.getEventCount()).isEqualTo(2);
        assertThat(group.getActorId()).isEqualTo(otherReader);
        assertThat(group.getSeq()).isGreaterThan(firstSeq);
        assertThat(published.stream(NotificationCreatedEvent.class)).hasSize(2)
                .allSatisfy(created -> assertThat(created.notificationId()).isEqualTo(group.getId()));
    }

    @Test
    void aReactionAfterTheGroupIsReadOpensANewOne() {
        events.publishEvent(new ReactionPostedEvent(author, messageOf(recipient)));
        notifications.markAllRead(recipient);

        events.publishEvent(new ReactionPostedEvent(otherReader, messageOf(recipient)));

        assertThat(notifications.findAll()).hasSize(2)
                .extracting(NotificationEntity::getEventCount).containsOnly(1);
        assertThat(notifications.countByUserIdAndReadFalse(recipient)).isEqualTo(1);
    }

    @Test
    void aReactionFromAHiddenMemberNeitherOpensNorTakesOverAGroup() {
        events.publishEvent(new ReactionPostedEvent(author, messageOf(recipient)));
        hide(otherReader);

        events.publishEvent(new ReactionPostedEvent(otherReader, messageOf(recipient)));

        NotificationEntity group = notifications.findAll().getFirst();
        assertThat(notifications.count()).isEqualTo(1);
        assertThat(group.getActorId()).isEqualTo(author);
        assertThat(group.getEventCount()).isEqualTo(1);
        assertThat(published.stream(NotificationCreatedEvent.class)).hasSize(1);
    }

    @Test
    void aGroupLedByAMemberHiddenSinceIsLeftAndTheNextReactionOpensAVisibleOne() {
        events.publishEvent(new ReactionPostedEvent(otherReader, messageOf(recipient)));
        hide(otherReader);

        events.publishEvent(new ReactionPostedEvent(author, messageOf(recipient)));

        assertThat(notifications.findAll()).singleElement().satisfies(group -> {
            assertThat(group.getActorId()).isEqualTo(author);
            assertThat(group.getEventCount()).isEqualTo(1);
        });
    }

    @Test
    void nobodyIsNotifiedOfTheirOwnReaction() {
        events.publishEvent(new ReactionPostedEvent(recipient, messageOf(recipient)));

        assertThat(notifications.count()).isZero();
        assertThat(published.stream(NotificationCreatedEvent.class)).isEmpty();
    }

    @Test
    void newChaptersLightTheBellOfEachReaderAwaitingThem() {
        when(libraryEntries.readerIdsAwaitingChapters(novel)).thenReturn(List.of(otherReader, recipient));

        events.publishEvent(new ChaptersAddedEvent(novel, chapter, 3));

        assertThat(notifications.findAll()).hasSize(2).allSatisfy(notification -> {
            assertThat(notification.getType()).isEqualTo(NotificationType.NEW_CHAPTER);
            assertThat(notification.getActorId()).isNull();
            assertThat(notification.getNovelId()).isEqualTo(novel);
            assertThat(notification.getChapterId()).isEqualTo(chapter);
            assertThat(notification.getEventCount()).isEqualTo(3);
        });

        assertThat(published.stream(NotificationCreatedEvent.class))
                .extracting(NotificationCreatedEvent::recipientId)
                .containsExactlyInAnyOrder(recipient, otherReader);
    }

    private MessagePostedEvent messageOf(long messageAuthor) {
        return new MessagePostedEvent(
                SourceKind.CHAPTER_COMMENT, MESSAGE_ID, messageAuthor, chapter, null, "Mon message");
    }

    private MessagePostedEvent message(String body) {
        return new MessagePostedEvent(SourceKind.PASSAGE_COMMENT, MESSAGE_ID, author, chapter, BLOCK_INDEX, body);
    }

    private void hide(long member) {
        entities.getEntityManager()
                .createNativeQuery(
                        "INSERT INTO social_restriction (owner_id, member_id, kind) VALUES (:owner, :member, 'MUTE')")
                .setParameter("owner", recipient)
                .setParameter("member", member)
                .executeUpdate();
    }

    private long insert(String sql, Map<String, Object> parameters) {
        var query = entities.getEntityManager().createNativeQuery(sql);
        parameters.forEach(query::setParameter);

        return ((Number) query.getSingleResult()).longValue();
    }
}
