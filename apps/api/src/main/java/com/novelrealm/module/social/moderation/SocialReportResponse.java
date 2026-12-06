package com.novelrealm.module.social.moderation;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.social.moderation.SocialReportRequest.ReportReason;

public record SocialReportResponse(long id, long reporterId, long memberId, String kind, @Nullable Long postId,
        @Nullable ReportReason reasonCode, @Nullable String reason, Instant createdAt) {}
