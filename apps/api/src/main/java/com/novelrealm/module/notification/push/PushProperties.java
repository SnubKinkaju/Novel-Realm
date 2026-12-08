package com.novelrealm.module.notification.push;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * The push notifications, under {@code app.push}. See docs/operations/configuration.md.
 *
 * @param credentialsBase64 the JSON key of the Firebase service account, in base64 ({@code FIREBASE_CREDENTIALS_BASE64});
 *                          empty, the server sends no push
 * @param endpoint          the address of the FCM HTTP v1 API, which tests replace
 */
@ConfigurationProperties(prefix = "app.push")
record PushProperties(
        @DefaultValue("") String credentialsBase64,
        @DefaultValue("https://fcm.googleapis.com") String endpoint) {
}
