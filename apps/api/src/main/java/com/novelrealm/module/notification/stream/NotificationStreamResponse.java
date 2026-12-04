package com.novelrealm.module.notification.stream;

/**
 * The data of the event {@code notification} of the stream of the bell: where the bell of the user stands, read once
 * the change is committed. The client fetches what came since its own seq through {@code GET /api/notifications}.
 *
 * @param seq the highest seq of the notifications of the user, 0 when they have none
 * @param unreadCount the badge of the bell
 */
public record NotificationStreamResponse(long seq, long unreadCount) {
}
