package com.novelrealm.module.notification.push;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.novelrealm.module.notification.bell.NotificationCreatedEvent;
import com.novelrealm.module.notification.bell.NotificationResponse;
import com.novelrealm.module.notification.bell.NotificationService;
import com.novelrealm.module.notification.bell.NotificationType;
import com.novelrealm.module.notification.device.PushDeviceService;

/**
 * Rings the devices of the recipient once the notification is committed, on the threads of the push: the request that
 * posted the message never waits for FCM, and a message rolled back rings nobody.
 *
 * <p>The message carries what the app needs to show the notification without asking the server: the actor's pseudo
 * and the novel's title, never the text of the message, which stays on the server.
 */
@Component
class PushDispatchListener {

    private static final Logger log = LoggerFactory.getLogger(PushDispatchListener.class);

    static final String SOCIAL = "social";
    static final String CHAPTERS = "chapters";

    private final NotificationService notificationService;
    private final PushDeviceService deviceService;
    private final PushPort pushPort;
    private final Executor pushExecutor;

    PushDispatchListener(
            NotificationService notificationService,
            PushDeviceService deviceService,
            PushPort pushPort,
            @Qualifier(PushConfig.PUSH_EXECUTOR) Executor pushExecutor) {
        this.notificationService = notificationService;
        this.deviceService = deviceService;
        this.pushPort = pushPort;
        this.pushExecutor = pushExecutor;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void onCreated(NotificationCreatedEvent event) {
        pushExecutor.execute(() -> dispatchSafely(event));
    }

    /** A push that fails is logged and dropped: the bell still holds the notification, and the thread lives on. */
    void dispatchSafely(NotificationCreatedEvent event) {
        try {
            dispatch(event);
        } catch (RuntimeException ex) {
            log.warn("Push of notification {} not dispatched: {}", event.notificationId(), ex.toString());
        }
    }

    void dispatch(NotificationCreatedEvent event) {
        List<String> tokens = deviceService.tokensShowing(event.recipientId(), event.type());

        if (tokens.isEmpty()) {
            return;
        }

        notificationService.find(event.notificationId()).ifPresent(notification -> {
            Map<String, String> data = dataOf(event.recipientId(), notification);
            boolean urgent = isUrgent(event.type());
            String collapseKey = collapseKeyOf(event.type());

            tokens.forEach(token -> ringSafely(new PushRequest(token, data, urgent, collapseKey), event));
        });
    }

    /** A reply or a mention wakes the device at once; a reaction or new chapters wait until it is awake. */
    static boolean isUrgent(NotificationType type) {
        return switch (type) {
            case COMMENT_REPLY, MENTION -> true;
            case REACTION, NEW_CHAPTER -> false;
        };
    }

    /** One key per category, within the four FCM keeps per device: the reactions share the key of the social ones. */
    static String collapseKeyOf(NotificationType type) {
        return switch (type) {
            case COMMENT_REPLY, MENTION, REACTION -> SOCIAL;
            case NEW_CHAPTER -> CHAPTERS;
        };
    }

    /** One device that fails never keeps the others from ringing. */
    private void ringSafely(PushRequest request, NotificationCreatedEvent event) {
        try {
            ring(request, event);
        } catch (RuntimeException ex) {
            log.warn("Push of notification {} to one device failed: {}", event.notificationId(), ex.toString());
        }
    }

    private void ring(PushRequest request, NotificationCreatedEvent event) {
        PushStatus status = pushPort.send(request);

        switch (status) {
            case TOKEN_GONE -> deviceService.forget(request.token());
            case FAILED -> log.warn("Push of notification {} failed", event.notificationId());
            case SENT, DISABLED -> log.debug("Push of notification {}: {}", event.notificationId(), status);
        }
    }

    /** The fields of the notification, as strings, those without a value left out. */
    static Map<String, String> dataOf(Long recipientId, NotificationResponse notification) {
        Map<String, String> data = new HashMap<>();
        data.put("recipientId", recipientId.toString());
        data.put("notificationId", notification.id().toString());
        data.put("seq", notification.seq().toString());
        data.put("type", notification.type().name());
        putIfPresent(data, "actorPseudo", notification.actorPseudo());
        putIfPresent(data, "novelId", notification.novelId());
        putIfPresent(data, "novelTitle", notification.novelTitle());
        putIfPresent(data, "chapterId", notification.chapterId());
        putIfPresent(data, "chapterNumber", notification.chapterNumber());
        putIfPresent(data, "commentKind", notification.commentKind());
        putIfPresent(data, "commentId", notification.commentId());
        putIfPresent(data, "blockIndex", notification.blockIndex());
        data.put("eventCount", Integer.toString(notification.eventCount()));

        return data;
    }

    private static void putIfPresent(Map<String, String> data, String key, Object value) {
        if (value != null) {
            data.put(key, value.toString());
        }
    }
}
