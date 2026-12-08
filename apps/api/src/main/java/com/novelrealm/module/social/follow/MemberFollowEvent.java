package com.novelrealm.module.social.follow;

public record MemberFollowEvent(long followId, long recipientId, long actorId, FollowNoticeKind kind) {

    public enum FollowNoticeKind { NEW_FOLLOWER, FOLLOW_REQUEST, FOLLOW_REQUEST_ACCEPTED }
}
