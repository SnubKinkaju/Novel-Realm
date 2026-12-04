package com.novelrealm.module.notification.device;

import java.time.Instant;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.notification.bell.NotificationType;

/**
 * A device that the server rings through FCM, by its registration token. The device states whether it shows
 * notifications at all and which of its channels are on, so that the server rings only a device that will show
 * something. It is written in SQL ({@link PushDeviceRepository#upsert}), and read here.
 */
@Entity
@Table(name = "push_device")
class PushDeviceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, unique = true, length = PushDeviceRequest.MAX_TOKEN_LENGTH)
    private String token;

    @Column(name = "notifications_enabled", nullable = false)
    private boolean notificationsEnabled;

    @Column(name = "social_enabled", nullable = false)
    private boolean socialEnabled;

    @Column(name = "reactions_enabled", nullable = false)
    private boolean reactionsEnabled;

    @Column(name = "chapters_enabled", nullable = false)
    private boolean chaptersEnabled;

    @Column(name = "app_version", length = PushDeviceRequest.MAX_VERSION_LENGTH)
    private @Nullable String appVersion;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "last_seen_at", nullable = false)
    private Instant lastSeenAt;

    protected PushDeviceEntity() {
    }

    boolean shows(NotificationType type) {
        if (!notificationsEnabled) {
            return false;
        }

        return switch (type) {
            case COMMENT_REPLY, MENTION -> socialEnabled;
            case REACTION -> reactionsEnabled;
            case NEW_CHAPTER -> chaptersEnabled;
        };
    }

    Long getUserId() {
        return userId;
    }

    String getToken() {
        return token;
    }
}
