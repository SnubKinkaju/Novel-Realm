package com.novelrealm.module.notification.push;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import tools.jackson.databind.json.JsonMapper;

import com.novelrealm.module.notification.bell.NotificationCreatedEvent;
import com.novelrealm.module.notification.bell.NotificationResponse;
import com.novelrealm.module.notification.bell.NotificationService;
import com.novelrealm.module.notification.bell.NotificationType;
import com.novelrealm.module.notification.device.PushDeviceService;
import com.novelrealm.module.notification.read.NotificationReadEvent;

/**
 * Rings the devices of the recipient once the notification is committed, on the threads of the push: the request that
 * posted the message never waits for FCM, and a message rolled back rings nobody.
 *
 * <p>The message carries what the app needs to show the notification without asking the server: the actor's pseudo
 * and the novel's title, never the text of the message, which stays on the server. The locators of the novel and the
 * chapter travel as the JSON of the bell's, so the app opens them among its own rows.
 */
@Component
class PushDispatchListener {

    private static final Logger log = LoggerFactory.getLogger(PushDispatchListener.class);

    static final String SOCIAL = "social";
    private static final String READ_SYNC = "notification-read";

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
        submit(event.recipientId(), () -> dispatch(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void onRead(NotificationReadEvent event) {
        submit(event.userId(), () -> {
            Map<String, String> data = Map.of("recipientId", event.userId().toString(), "sync", READ_SYNC);
            deviceService.tokensOf(event.userId()).forEach(token -> send(new PushRequest(token, data, false, READ_SYNC)));
        });
    }

    void submit(Long recipient, Runnable dispatch) {
        pushExecutor.execute(() -> {
            try {
                dispatch.run();
            } catch (RuntimeException ex) {
                log.warn("Push for recipient {} not dispatched: {}", recipient, ex.toString());
            }
        });
    }

    private void dispatch(NotificationCreatedEvent event) {
        List<String> tokens = deviceService.tokensShowing(event.recipientId(), event.type());

        if (tokens.isEmpty()) {
            return;
        }

        notificationService.find(event.notificationId())
                .filter(notification -> !notification.read() && !notification.actorDeleted())
                .ifPresent(notification -> {
                    Map<String, String> data = dataOf(event.recipientId(), notification);
                    boolean urgent = isUrgent(event.type());

                    tokens.forEach(token -> send(new PushRequest(token, data, urgent, SOCIAL)));
                });
    }

    /** A reply or a mention wakes the device at once; a reaction waits until it is awake. */
    static boolean isUrgent(NotificationType type) {
        return switch (type) {
            case COMMENT_REPLY, MENTION -> true;
            case REACTION -> false;
        };
    }

    /** One device that fails never keeps the others from ringing. */
    void send(PushRequest request) {
        try {
            PushStatus status = pushPort.send(request);

            switch (status) {
                case TOKEN_GONE -> deviceService.forget(request.token());
                case FAILED -> log.warn("Push failed for {}", request.collapseKey());
                case SENT, DISABLED -> log.debug("Push for {}: {}", request.collapseKey(), status);
            }
        } catch (RuntimeException ex) {
            log.warn("Push for {} to one device failed: {}", request.collapseKey(), ex.toString());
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
        putIfPresent(data, "novelRef", json(notification.novelRef()));
        putIfPresent(data, "chapterRef", json(notification.chapterRef()));

        return data;
    }

    private static @Nullable String json(@Nullable Object locator) {
        return locator == null ? null : JsonMapper.shared().writeValueAsString(locator);
    }

    private static void putIfPresent(Map<String, String> data, String key, @Nullable Object value) {
        if (value != null) {
            data.put(key, value.toString());
        }
    }
}
