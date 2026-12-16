package com.novelrealm.module.sync.setting;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.sync.exchange.SyncRequest.SyncPreference;

/**
 * A setting of a member as the server holds it.
 *
 * @param value     its value as compact JSON text
 * @param changedBy the device whose change won last, null when none is known
 */
public record MemberPreferenceProjection(String key, String value, long at, @Nullable UUID changedBy, long seq) {

    public SyncPreference toPull() {
        return new SyncPreference(key, value, at);
    }
}
