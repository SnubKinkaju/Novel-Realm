package com.novelrealm.module.messaging.delivery;

public record DirectPushEvent(long recipientId, long conversationId, long messageId) {}
