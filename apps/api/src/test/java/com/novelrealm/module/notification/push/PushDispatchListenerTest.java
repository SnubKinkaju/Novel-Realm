package com.novelrealm.module.notification.push;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.novelrealm.module.discussion.message.SourceKind;
import com.novelrealm.module.notification.bell.NotificationCreatedEvent;
import com.novelrealm.module.notification.bell.NotificationResponse;
import com.novelrealm.module.notification.bell.NotificationService;
import com.novelrealm.module.notification.bell.NotificationType;
import com.novelrealm.module.notification.device.PushDeviceService;

@ExtendWith(MockitoExtension.class)
class PushDispatchListenerTest {

    private static final long RECIPIENT = 1L;
    private static final long NOTIFICATION = 5L;
    private static final NotificationCreatedEvent REPLY =
            new NotificationCreatedEvent(NOTIFICATION, RECIPIENT, NotificationType.COMMENT_REPLY);

    @Mock
    private NotificationService notificationService;

    @Mock
    private PushDeviceService deviceService;

    private final List<PushRequest> sent = new ArrayList<>();
    private PushStatus answer = PushStatus.SENT;
    private PushDispatchListener listener;

    @BeforeEach
    void setUp() {
        PushPort port = request -> {
            sent.add(request);

            return answer;
        };

        listener = new PushDispatchListener(notificationService, deviceService, port, Runnable::run);
    }

    @Test
    void aReplyRingsEachDeviceOfTheRecipientAtOnce() {
        when(deviceService.tokensShowing(RECIPIENT, NotificationType.COMMENT_REPLY)).thenReturn(List.of("a", "b"));
        when(notificationService.find(NOTIFICATION)).thenReturn(Optional.of(notification(NotificationType.COMMENT_REPLY)));

        listener.onCreated(REPLY);

        assertThat(sent).extracting(PushRequest::token).containsExactly("a", "b");
        assertThat(sent).allSatisfy(request -> {
            assertThat(request.urgent()).isTrue();
            assertThat(request.collapseKey()).isEqualTo(PushDispatchListener.SOCIAL);
        });
    }

    @Test
    void thePushNamesTheActorAndTheNovelButNeverCarriesTheMessage() {
        when(deviceService.tokensShowing(RECIPIENT, NotificationType.COMMENT_REPLY)).thenReturn(List.of("a"));
        when(notificationService.find(NOTIFICATION)).thenReturn(Optional.of(notification(NotificationType.COMMENT_REPLY)));

        listener.onCreated(REPLY);

        assertThat(sent.getFirst().data())
                .containsEntry("recipientId", "1")
                .containsEntry("notificationId", "5")
                .containsEntry("seq", "41")
                .containsEntry("type", "COMMENT_REPLY")
                .containsEntry("actorPseudo", "Bob")
                .containsEntry("novelTitle", "Le roman")
                .containsEntry("chapterId", "4")
                .containsEntry("commentKind", "PASSAGE_COMMENT")
                .doesNotContainKey("excerpt")
                .doesNotContainValue("Bien vu")
                .doesNotContainKey("novelCoverUrl");
    }

    @Test
    void newChaptersWaitForTheDeviceToBeAwake() {
        when(deviceService.tokensShowing(RECIPIENT, NotificationType.NEW_CHAPTER)).thenReturn(List.of("a"));
        when(notificationService.find(NOTIFICATION)).thenReturn(Optional.of(notification(NotificationType.NEW_CHAPTER)));

        listener.onCreated(new NotificationCreatedEvent(NOTIFICATION, RECIPIENT, NotificationType.NEW_CHAPTER));

        assertThat(sent).singleElement().satisfies(request -> {
            assertThat(request.urgent()).isFalse();
            assertThat(request.collapseKey()).isEqualTo(PushDispatchListener.CHAPTERS);
        });
    }

    @Test
    void aRecipientWithoutADeviceCostsNoReading() {
        when(deviceService.tokensShowing(RECIPIENT, NotificationType.COMMENT_REPLY)).thenReturn(List.of());

        listener.onCreated(REPLY);

        verifyNoInteractions(notificationService);
        assertThat(sent).isEmpty();
    }

    @Test
    void aTokenFcmNoLongerKnowsIsForgotten() {
        answer = PushStatus.TOKEN_GONE;
        when(deviceService.tokensShowing(RECIPIENT, NotificationType.COMMENT_REPLY)).thenReturn(List.of("dead"));
        when(notificationService.find(NOTIFICATION)).thenReturn(Optional.of(notification(NotificationType.COMMENT_REPLY)));

        listener.onCreated(REPLY);

        verify(deviceService).forget("dead");
    }

    @Test
    void aFailedPushKeepsTheDevice() {
        answer = PushStatus.FAILED;
        when(deviceService.tokensShowing(RECIPIENT, NotificationType.COMMENT_REPLY)).thenReturn(List.of("a"));
        when(notificationService.find(NOTIFICATION)).thenReturn(Optional.of(notification(NotificationType.COMMENT_REPLY)));

        listener.onCreated(REPLY);

        verify(deviceService, never()).forget(any());
    }

    private static NotificationResponse notification(NotificationType type) {
        return new NotificationResponse(NOTIFICATION, 41L, type, 2L, "Bob", null, 3L, "Le roman", "/cover.png", 4L, 7,
                "Le pont", SourceKind.PASSAGE_COMMENT, 9L, 12, "Bien vu", false, Instant.EPOCH);
    }
}
