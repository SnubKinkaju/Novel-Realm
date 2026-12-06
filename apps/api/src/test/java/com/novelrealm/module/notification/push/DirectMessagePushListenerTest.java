package com.novelrealm.module.notification.push;

import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;

import com.novelrealm.module.messaging.delivery.DirectPushEvent;
import com.novelrealm.module.messaging.delivery.MessagingPushService;
import com.novelrealm.module.notification.device.PushDeviceService;

class DirectMessagePushListenerTest {

    private final MessagingPushService messages = mock(MessagingPushService.class);
    private final PushDeviceService devices = mock(PushDeviceService.class);
    private final PushDispatchListener dispatcher = mock(PushDispatchListener.class);
    private final DirectMessagePushListener listener = new DirectMessagePushListener(messages, devices, dispatcher);
    private final DirectPushEvent event = new DirectPushEvent(7, 11, 42);

    @Test
    void sendsOnlyTheAuthorizedPreviewToEnabledDevices() {
        var payload = Map.of("payloadType", "DIRECT_MESSAGE", "conversationId", "11", "groupKey", "dm:11", "preview", "Nouveau message");
        when(devices.enabledTokens(7)).thenReturn(List.of("test-token"));
        when(messages.payload(event)).thenReturn(Optional.of(payload));
        dispatch();
        verify(dispatcher).send(new PushRequest("test-token", payload, true, "dm:11"));
    }

    @Test
    void mutedReadOrBlockedMessagesNeverReachTheFcmAdapter() {
        when(devices.enabledTokens(7)).thenReturn(List.of("test-token"));
        when(messages.payload(event)).thenReturn(Optional.empty());
        dispatch();
        verify(dispatcher).submit(ArgumentMatchers.eq(7L), ArgumentMatchers.any(Runnable.class));
        verifyNoMoreInteractions(dispatcher);
    }

    private void dispatch() {
        doAnswer(call -> {
            call.getArgument(1, Runnable.class).run();

            return null;
        }).when(dispatcher).submit(ArgumentMatchers.eq(7L), ArgumentMatchers.any(Runnable.class));

        listener.message(event);
    }
}
