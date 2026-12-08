package com.novelrealm.module.notification.social;

import java.time.Instant;
import java.util.List;

import org.jspecify.annotations.Nullable;

public record SocialInboxResponse(List<SocialNoticeResponse> items, @Nullable String nextCursor, long unreadCount) {

    /** Keep kind open-ended so older clients can skip unfamiliar notices. */
    public record SocialNoticeResponse(String id, long seq, String kind, boolean read, Instant createdAt,
            @Nullable Long actorId, @Nullable String actorPseudo, @Nullable String actorAvatarUrl,
            @Nullable Long novelId, @Nullable String novelTitle, @Nullable Long chapterId, @Nullable Integer chapterNumber,
            @Nullable String commentKind, @Nullable Long commentId, @Nullable Integer blockIndex,
            @Nullable String excerpt, int eventCount) {}
}
