package com.novelrealm.module.social.membercomments;

import org.jspecify.annotations.Nullable;

record MemberCommentsRequest(long member, boolean preview, @Nullable String cursor, int limit) {}
