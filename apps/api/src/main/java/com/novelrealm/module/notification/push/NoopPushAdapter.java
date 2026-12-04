package com.novelrealm.module.notification.push;

/** The push of a server without FCM credentials: nothing leaves, and the bell works as before. */
class NoopPushAdapter implements PushPort {

    @Override
    public PushStatus send(PushRequest request) {
        return PushStatus.DISABLED;
    }
}
