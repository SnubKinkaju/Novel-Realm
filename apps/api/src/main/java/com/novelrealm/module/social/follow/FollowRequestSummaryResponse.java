package com.novelrealm.module.social.follow;

import java.util.List;

import com.novelrealm.module.social.member.MemberFaceResponse;

/** {@code faces} are up to three of the newest received requests. */
public record FollowRequestSummaryResponse(long received, long sent, List<MemberFaceResponse> faces) {}
