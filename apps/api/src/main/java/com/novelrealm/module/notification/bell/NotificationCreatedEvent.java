package com.novelrealm.module.notification.bell;

/**
 * A notification was written in the transaction under way. Its listeners that ring a device wait for the commit:
 * a rolled-back message rings nobody.
 */
public record NotificationCreatedEvent(Long notificationId, Long recipientId, NotificationType type) {
}
