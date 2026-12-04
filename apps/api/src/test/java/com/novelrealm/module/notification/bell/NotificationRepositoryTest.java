package com.novelrealm.module.notification.bell;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import jakarta.persistence.Query;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.discussion.message.MessagePostedEvent;
import com.novelrealm.module.discussion.message.SourceKind;
import com.novelrealm.module.notification.bell.NotificationRepository.ChapterTitleProjection;

@DataJpaTest
@Import(PostgresContainerConfiguration.class)
class NotificationRepositoryTest {

    private static final PageRequest FIRST_PAGE = PageRequest.of(0, 10);
    private static final Instant EARLIER = Instant.parse("2026-01-01T10:00:00Z");
    private static final Instant LATER = Instant.parse("2026-01-02T10:00:00Z");

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private NotificationRepository notifications;

    private long recipient;
    private long other;
    private long actor;
    private long novel;
    private long chapter;

    @BeforeEach
    void seed() {
        recipient = reader("recipient");
        other = reader("other");
        actor = reader("actor");
        novel = insertNovel();
        chapter = insertChapter(3, "Le pont");
    }

    @Test
    void listsTheBellOfItsUserNewestFirst() {
        long older = notify(recipient);
        long newer = notify(recipient);
        notify(other);
        postedAt(older, EARLIER);
        postedAt(newer, LATER);

        List<NotificationEntity> bell = notifications.findForUser(recipient, false, FIRST_PAGE).getContent();

        assertThat(bell).extracting(NotificationEntity::getId).containsExactly(newer, older);
    }

    @Test
    void listsTheUnreadOnlyWhenAsked() {
        long read = notify(recipient);
        long unread = notify(recipient);
        entities.find(NotificationEntity.class, read).markRead();
        entities.flush();

        assertThat(notifications.findForUser(recipient, true, FIRST_PAGE).getContent())
                .extracting(NotificationEntity::getId).containsExactly(unread);
        assertThat(notifications.findForUser(recipient, true, FIRST_PAGE).getTotalElements()).isEqualTo(1);
        assertThat(notifications.countByUserIdAndReadFalse(recipient)).isEqualTo(1);
    }

    @Test
    void marksAllTheBellOfItsUserRead() {
        notify(recipient);
        notify(recipient);
        notify(other);

        int marked = notifications.markAllRead(recipient);

        assertThat(marked).isEqualTo(2);
        assertThat(notifications.countByUserIdAndReadFalse(recipient)).isZero();
        assertThat(notifications.countByUserIdAndReadFalse(other)).isEqualTo(1);
    }

    @Test
    void findsANotificationOnlyForItsUser() {
        long mine = notify(recipient);

        assertThat(notifications.findByIdAndUserId(mine, recipient)).isPresent();
        assertThat(notifications.findByIdAndUserId(mine, other)).isEmpty();
    }

    @Test
    void readsTheNumbersAndTitlesOfTheChapters() {
        long another = insertChapter(4, "La rive");

        List<ChapterTitleProjection> titles = notifications.findChapterTitles(List.of(chapter, another));

        assertThat(titles)
                .extracting(
                        ChapterTitleProjection::getId,
                        ChapterTitleProjection::getChapterNumber,
                        ChapterTitleProjection::getTitle)
                .containsExactlyInAnyOrder(tuple(chapter, 3, "Le pont"), tuple(another, 4, "La rive"));
    }

    private long notify(long userId) {
        MessagePostedEvent message =
                new MessagePostedEvent(SourceKind.CHAPTER_COMMENT, 1L, actor, chapter, null, "hello");
        return entities.persistAndFlush(
                new NotificationEntity(NotificationType.COMMENT_REPLY, userId, novel, message)).getId();
    }

    private void postedAt(long notificationId, Instant createdAt) {
        nativeQuery("UPDATE notification SET created_at = :createdAt WHERE id = :id",
                Map.of("createdAt", createdAt, "id", notificationId)).executeUpdate();
        entities.clear();
    }

    private long reader(String pseudo) {
        return insert("""
                INSERT INTO users (pseudo, email, provider, created_at, updated_at)
                VALUES (:pseudo, :email, 'LOCAL', now(), now()) RETURNING id
                """, Map.of("pseudo", pseudo, "email", pseudo + "@example.com"));
    }

    private long insertNovel() {
        return insert("""
                INSERT INTO novels (title, author, description, status, created_at, updated_at)
                VALUES ('Novel', 'Author', 'Description', 'ONGOING', now(), now()) RETURNING id
                """, Map.of());
    }

    private long insertChapter(int number, String title) {
        return insert("""
                INSERT INTO chapters (novel_id, chapter_number, title, content, created_at, updated_at)
                VALUES (:novelId, :number, :title, 'Text', now(), now()) RETURNING id
                """, Map.of("novelId", novel, "number", number, "title", title));
    }

    private long insert(String sql, Map<String, Object> parameters) {
        return ((Number) nativeQuery(sql, parameters).getSingleResult()).longValue();
    }

    private Query nativeQuery(String sql, Map<String, Object> parameters) {
        Query query = entities.getEntityManager().createNativeQuery(sql);
        parameters.forEach(query::setParameter);

        return query;
    }
}
