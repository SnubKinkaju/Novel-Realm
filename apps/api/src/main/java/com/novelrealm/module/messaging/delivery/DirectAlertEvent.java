package com.novelrealm.module.messaging.delivery;

/** The recipient's posted previews need a fresh read. Carries neither a message nor a read receipt for the peer. */
public record DirectAlertEvent(long recipientId) {}
