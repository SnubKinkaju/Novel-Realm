package com.novelrealm.module.social.conversation;

import java.time.Instant;

import com.novelrealm.module.social.feed.SocialPostResponse.SocialActorResponse;

public record SocialReplyResponse(long id, SocialActorResponse author, String body, Instant publishedAt, boolean mine) {}
