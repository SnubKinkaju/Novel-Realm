package com.novelrealm.module.notification.push;

/** Rings a device. */
interface PushPort {

    PushStatus send(PushRequest request);
}
