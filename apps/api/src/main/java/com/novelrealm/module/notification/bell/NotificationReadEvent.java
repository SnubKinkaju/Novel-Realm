package com.novelrealm.module.notification.bell;

/** The user marked one or all of their notifications read, in the transaction under way: their badge changed. */
public record NotificationReadEvent(Long userId) {
}
