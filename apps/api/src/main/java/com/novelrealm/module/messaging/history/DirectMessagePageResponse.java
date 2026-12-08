package com.novelrealm.module.messaging.history;

import java.util.List;

import org.jspecify.annotations.Nullable;

public record DirectMessagePageResponse(List<DirectMessageResponse> items, @Nullable Long beforeCursor, @Nullable Long afterCursor) {}
