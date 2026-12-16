package com.novelrealm.module.notification.device;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

/**
 * A device that registers, or tells again the state of its notifications: at sign-in, when FCM renews its token, and
 * each time the app starts.
 *
 * @param token                 the FCM registration token of the app on the device
 * @param notificationsEnabled  whether Android lets the app show notifications at all
 * @param socialEnabled         the channel of the replies and the mentions
 * @param reactionsEnabled      the channel of the reactions
 * @param appVersion            the version of the app, such as 1.5.0, or dev
 * @param syncDeviceId          the device as the sync names it, so that a change it pushed does not ring it back;
 *                              null from an app without the sync, which keeps the one stored
 */
record PushDeviceRequest(
        @NotBlank(message = "{PUSH_TOKEN_REQUIRED}")
        @Size(max = MAX_TOKEN_LENGTH, message = "{PUSH_TOKEN_TOO_LONG}")
        String token,

        boolean notificationsEnabled,
        boolean socialEnabled,
        boolean reactionsEnabled,

        @Size(max = MAX_VERSION_LENGTH, message = "{APP_VERSION_TOO_LONG}")
        @Nullable String appVersion,

        @Nullable UUID syncDeviceId
) {

    static final int MAX_TOKEN_LENGTH = 512;
    static final int MAX_VERSION_LENGTH = 20;
}
