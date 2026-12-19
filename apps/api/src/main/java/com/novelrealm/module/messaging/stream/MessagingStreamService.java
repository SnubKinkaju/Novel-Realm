package com.novelrealm.module.messaging.stream;

import java.time.Instant;

import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.novelrealm.module.account.directory.AccountDeletedEvent;
import com.novelrealm.module.messaging.access.ConversationAccessProjection;
import com.novelrealm.module.messaging.access.MessagingAccessService;
import com.novelrealm.module.messaging.delivery.DirectAlertEvent;
import com.novelrealm.module.messaging.stream.MessagingEvent.EventKind;
import com.novelrealm.platform.stream.EventStreamService;

@Service
public class MessagingStreamService {

    /** A bound against a client that names a new device on every stream; a reader has far fewer devices. */
    static final int DEVICES_PER_USER = 10;

    private final EventStreamService streams;
    private final ApplicationEventPublisher events;

    private final MessagingAccessService access;

    MessagingStreamService(EventStreamService streams, ApplicationEventPublisher events, MessagingAccessService access) {
        this.access = access;
        this.streams = streams;
        this.events = events;
    }

    /**
     * Opens a stream of the user, which replaces the stream the same device opened before: a device that reconnects
     * never evicts the user's other devices, as a limit by count did once the streams it left behind added up. The
     * stream of a device also carries the discussion of the chapters it follows (module discussion, live).
     */
    public SseEmitter open(long user, @Nullable String device) {
        return streams.open("messaging:" + user, EventStreamService.deviceOf(user, device), DEVICES_PER_USER);
    }

    public void changed(ConversationAccessProjection context, @Nullable Long message, EventKind kind, boolean peer) {
        events.publishEvent(new MessagingEvent(context.viewer(), context.id(), message, kind, null));

        if (peer && !context.peerDeleted() && !context.peerState().equals("DECLINED")) {
            events.publishEvent(new MessagingEvent(context.peer(), context.id(), message, kind, null));
        }
    }

    public void refreshAlerts(long recipient) {
        events.publishEvent(new DirectAlertEvent(recipient));
    }

    public void typing(ConversationAccessProjection context, boolean typing) {
        events.publishEvent(new MessagingEvent(context.peer(), context.id(), null, EventKind.TYPING, typing));
    }

    @TransactionalEventListener
    void committed(MessagingEvent event) {
        var expiresAt = Boolean.TRUE.equals(event.typing()) ? Instant.now().plusSeconds(5) : null;
        streams.publish("messaging:" + event.recipient(), "messaging", () -> {
            if (!access.visible(event.recipient(), event.conversationId())) {
                return new MessagingEvent.MessagingStreamResponse(null, null, EventKind.REFRESH, null, null);
            }

            return new MessagingEvent.MessagingStreamResponse(event.conversationId(), event.messageId(), event.kind(), event.typing(), expiresAt);
        });
    }

    @TransactionalEventListener
    void deleted(AccountDeletedEvent event) {
        streams.close("messaging:" + event.userId());
    }
}
