package com.novelrealm.module.notification.bell;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import com.novelrealm.module.discussion.message.MessagePostedEvent;
import com.novelrealm.module.discussion.message.SourceKind;

class NotificationEntityTest {

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void aMessageWithoutTextIsAGif(String body) {
        assertThat(NotificationEntity.excerptOf(body)).isEqualTo(NotificationEntity.GIF_ONLY_EXCERPT);
    }

    @Test
    void aShortMessageIsItsOwnExcerpt() {
        assertThat(NotificationEntity.excerptOf("  Quel chapitre !  ")).isEqualTo("Quel chapitre !");
    }

    @Test
    void aLongMessageIsCutWithAnEllipsisToTheColumnLength() {
        String excerpt = NotificationEntity.excerptOf("a".repeat(NotificationEntity.MAX_EXCERPT_LENGTH + 1));

        assertThat(excerpt).hasSize(NotificationEntity.MAX_EXCERPT_LENGTH).endsWith("…");
        assertThat(NotificationEntity.excerptOf("b".repeat(NotificationEntity.MAX_EXCERPT_LENGTH)))
                .isEqualTo("b".repeat(NotificationEntity.MAX_EXCERPT_LENGTH));
    }

    @Test
    void takesWhatItTellsFromThePostedMessage() {
        MessagePostedEvent message = new MessagePostedEvent(SourceKind.PASSAGE_COMMENT, 9L, 2L, 3L, 4, "hello");

        NotificationEntity notification = new NotificationEntity(NotificationType.MENTION, 1L, 5L, message);

        assertThat(notification.getUserId()).isEqualTo(1L);
        assertThat(notification.getType()).isEqualTo(NotificationType.MENTION);
        assertThat(notification.getActorId()).isEqualTo(2L);
        assertThat(notification.getNovelId()).isEqualTo(5L);
        assertThat(notification.getChapterId()).isEqualTo(3L);
        assertThat(notification.getCommentKind()).isEqualTo(SourceKind.PASSAGE_COMMENT);
        assertThat(notification.getCommentId()).isEqualTo(9L);
        assertThat(notification.getBlockIndex()).isEqualTo(4);
        assertThat(notification.getExcerpt()).isEqualTo("hello");
        assertThat(notification.isRead()).isFalse();
    }
}
