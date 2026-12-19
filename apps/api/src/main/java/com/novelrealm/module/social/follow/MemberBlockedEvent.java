package com.novelrealm.module.social.follow;

/** Both members lose access to their shared conversation. */
public record MemberBlockedEvent(long viewer, long member) {}
