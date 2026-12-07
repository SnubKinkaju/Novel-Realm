package com.novelrealm.module.notification.push;

import java.util.Objects;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import com.novelrealm.module.messaging.delivery.DirectPushEvent;
import com.novelrealm.module.messaging.delivery.MessagingPushService;
import com.novelrealm.module.notification.device.PushDeviceService;

@Component
class DirectMessagePushListener {

    private final MessagingPushService messages;
    private final PushDeviceService devices;
    private final PushDispatchListener dispatcher;

    DirectMessagePushListener(MessagingPushService messages, PushDeviceService devices, PushDispatchListener dispatcher) {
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
                        new PushRequest(token, data, true, Objects.requireNonNull(data.get("groupKey"))))));
            }
        });
    }
}
