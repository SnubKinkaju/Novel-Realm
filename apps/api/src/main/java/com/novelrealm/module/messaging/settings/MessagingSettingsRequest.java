package com.novelrealm.module.messaging.settings;

import org.jspecify.annotations.Nullable;

public record MessagingSettingsRequest(@Nullable AudienceChoice whoCanWrite, @Nullable Boolean useProfileDefault,
        @Nullable Boolean readReceipts, @Nullable Boolean pushPreviews) {

    public enum AudienceChoice { EVERYONE, FOLLOWING, NOBODY }
}
