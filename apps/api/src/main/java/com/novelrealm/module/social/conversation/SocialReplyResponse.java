package com.novelrealm.module.social.conversation;

import java.time.Instant;

import com.novelrealm.module.social.feed.SocialPostResponse.SocialActorResponse;

/** {@code removable} says the viewer may delete the reply: its author, the post's author or an administrator. */
public record SocialReplyResponse(long id, SocialActorResponse author, String body, Instant publishedAt, boolean mine,
        boolean removable) {}
