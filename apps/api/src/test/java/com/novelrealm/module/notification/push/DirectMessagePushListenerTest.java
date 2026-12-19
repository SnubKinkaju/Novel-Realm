package com.novelrealm.module.notification.push;

import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.scheduling.TaskScheduler;

import com.novelrealm.module.messaging.delivery.DirectAlertEvent;
import com.novelrealm.module.messaging.delivery.DirectPushEvent;
import com.novelrealm.module.messaging.delivery.MessagingPushService;
import com.novelrealm.module.notification.device.PushDeviceService;
import com.novelrealm.module.social.follow.MemberBlockedEvent;

class DirectMessagePushListenerTest {

    private final MessagingPushService messages = mock(MessagingPushService.class);
    private final PushDeviceService devices = mock(PushDeviceService.class);
    private final PushDispatchListener dispatcher = mock(PushDispatchListener.class);
    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    private final DirectMessagePushListener listener = new DirectMessagePushListener(messages, devices, dispatcher, scheduler);
    private final DirectPushEvent event = new DirectPushEvent(7, 11, 42);

    @Test
    void sendsOnlyTheAuthorizedPreviewToEnabledDevices() {
        var payload = Map.of("payloadType", "DIRECT_MESSAGE", "conversationId", "11", "groupKey", "dm:11", "preview", "Nouveau message");
        when(devices.enabledTokens(7)).thenReturn(List.of("test-token"));
        when(messages.payload(event)).thenReturn(Optional.of(payload));
        dispatch();
        verify(dispatcher).send(new PushRequest("test-token", payload, true, null));
    }

    @Test
    void mutedReadOrBlockedMessagesNeverReachTheFcmAdapter() {
        when(devices.enabledTokens(7)).thenReturn(List.of("test-token"));
        when(messages.payload(event)).thenReturn(Optional.empty());
        dispatch();
        verify(dispatcher).submit(ArgumentMatchers.eq(7L), ArgumentMatchers.any(Runnable.class));
        verifyNoMoreInteractions(dispatcher);
    }

    @Test
    void aBlockRefreshesBothMembersAndRepeatedReadsShareOneSilentRefresh() {
        var pending = new ArrayList<Runnable>();
        when(scheduler.getClock()).thenReturn(Clock.systemUTC());
        when(scheduler.schedule(ArgumentMatchers.any(Runnable.class), ArgumentMatchers.any(Instant.class))).thenAnswer(call -> {
            pending.add(call.getArgument(0, Runnable.class));

            return null;
        });

        when(devices.tokensOf(7L)).thenReturn(List.of("first", "second"));
        when(devices.tokensOf(8L)).thenReturn(List.of("other"));
        runDispatches();

        listener.blocked(new MemberBlockedEvent(7, 8));
        listener.changed(new DirectAlertEvent(7));
        listener.changed(new DirectAlertEvent(7));
        pending.forEach(Runnable::run);

        verify(dispatcher).send(refresh("first", "7"));
        verify(dispatcher).send(refresh("second", "7"));
        verify(dispatcher).send(refresh("other", "8"));
    }

    private PushRequest refresh(String token, String recipient) {
        return new PushRequest(token, Map.of("recipientId", recipient, "sync", "direct-messages"), false, "direct-messages");
    }

    private void dispatch() {
        runDispatches();
        listener.message(event);
    }

    private void runDispatches() {
        doAnswer(call -> {
            call.getArgument(1, Runnable.class).run();

            return null;
        }).when(dispatcher).submit(ArgumentMatchers.anyLong(), ArgumentMatchers.any(Runnable.class));
    }
}
