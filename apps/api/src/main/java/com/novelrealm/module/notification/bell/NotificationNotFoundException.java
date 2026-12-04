package com.novelrealm.module.notification.bell;

/**
 * A notification that does not exist or belongs to another user: both answer the same 404, so that the existence of
 * another user's notification is never confirmed.
 */
class NotificationNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    NotificationNotFoundException(Long id) {
        super("Notification introuvable (id " + id + ")");
    }
}
