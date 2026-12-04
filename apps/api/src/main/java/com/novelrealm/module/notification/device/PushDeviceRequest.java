package com.novelrealm.module.notification.device;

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
 * @param chaptersEnabled       the channel of the new chapters
 * @param appVersion            the version of the app, such as 1.5.0, or dev
 */
record PushDeviceRequest(
        @NotBlank(message = "Le jeton de l'appareil est obligatoire")
        @Size(max = MAX_TOKEN_LENGTH, message = "Le jeton de l'appareil est trop long")
        String token,

        boolean notificationsEnabled,
        boolean socialEnabled,
        boolean reactionsEnabled,
        boolean chaptersEnabled,

        @Size(max = MAX_VERSION_LENGTH, message = "La version de l'app est trop longue")
        @Nullable String appVersion
) {

    static final int MAX_TOKEN_LENGTH = 512;
    static final int MAX_VERSION_LENGTH = 20;
}
