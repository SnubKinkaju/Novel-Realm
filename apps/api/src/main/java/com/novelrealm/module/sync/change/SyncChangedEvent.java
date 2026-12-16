package com.novelrealm.module.sync.change;

import java.util.UUID;

/**
 * A batch changed rows of a member, published inside its transaction: once it commits, the member's other devices
 * may pull.
 *
 * @param userId   the member
 * @param deviceId the device that sent the batch, which holds its changes already
 */
public record SyncChangedEvent(long userId, UUID deviceId) {}
