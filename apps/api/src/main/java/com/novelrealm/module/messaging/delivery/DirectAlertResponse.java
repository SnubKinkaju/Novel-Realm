package com.novelrealm.module.messaging.delivery;

import java.util.List;

/** Only previews the recipient still allows, ordered from oldest to newest for Android's message history. */
public record DirectAlertResponse(long recipientId, long conversationId, long senderId, String senderName,
        List<PreviewResponse> messages) {

    public record PreviewResponse(long messageId, String previewKind, String preview, long sentAt) {}
}
