package com.novelrealm.module.notification.push;

import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import com.novelrealm.module.messaging.delivery.DirectAlertEvent;
import com.novelrealm.module.messaging.delivery.DirectPushEvent;
import com.novelrealm.module.messaging.delivery.MessagingPushService;
import com.novelrealm.module.notification.device.PushDeviceService;
import com.novelrealm.module.social.follow.MemberBlockedEvent;

@Component
class DirectMessagePushListener {

    private static final String DIRECT = "direct-messages";
    private static final Duration WINDOW = Duration.ofSeconds(2);
    private final Set<Long> pending = ConcurrentHashMap.newKeySet();
    private final TaskScheduler scheduler;
    private final MessagingPushService messages;
    private final PushDeviceService devices;
    private final PushDispatchListener dispatcher;

    DirectMessagePushListener(MessagingPushService messages, PushDeviceService devices, PushDispatchListener dispatcher,
            TaskScheduler scheduler) {
        this.scheduler = scheduler;
        this.messages = messages;
        this.devices = devices;
        this.dispatcher = dispatcher;
    }

    @TransactionalEventListener
    void message(DirectPushEvent event) {
        dispatcher.submit(event.recipientId(), () -> {
            var tokens = devices.enabledTokens(event.recipientId());

            if (!tokens.isEmpty()) {
                messages.payload(event).ifPresent(data -> tokens.forEach(token -> dispatcher.send(
                        new PushRequest(token, data, true, null))));
            }
        });
    }

    @TransactionalEventListener
    void blocked(MemberBlockedEvent event) {
        refresh(event.viewer());
        refresh(event.member());
    }

    @TransactionalEventListener
    void changed(DirectAlertEvent event) {
        refresh(event.recipientId());
    }

    /** Coalesce a burst of receipts without postponing a refresh indefinitely while a chat is active. */
    private void refresh(long recipient) {
        if (pending.add(recipient)) {
            try {
                scheduler.schedule(() -> dispatchRefresh(recipient), scheduler.getClock().instant().plus(WINDOW));
            } catch (RuntimeException ex) {
                pending.remove(recipient);

                throw ex;
            }
        }
    }

    private void dispatchRefresh(long recipient) {
        pending.remove(recipient);
        dispatcher.submit(recipient, () -> {
            var data = Map.of("recipientId", Long.toString(recipient), "sync", DIRECT);
            devices.tokensOf(recipient).forEach(token -> dispatcher.send(new PushRequest(token, data, false, DIRECT)));
        });
    }
}
