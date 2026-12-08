package com.novelrealm.module.messaging.settings;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.messaging.settings.MessagingSettingsRequest.AudienceChoice;

public record MessagingSettingsResponse(@Nullable AudienceChoice whoCanWrite, EffectiveAudience effectiveAudience,
        boolean readReceipts, boolean pushPreviews) {

    public enum EffectiveAudience { EVERYONE, FOLLOWING, FOLLOWERS, NOBODY }
}
