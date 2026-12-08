package com.novelrealm.module.social.member;

import org.jspecify.annotations.Nullable;

public record MemberFaceResponse(long id, String pseudo, @Nullable String avatarUrl) {}
