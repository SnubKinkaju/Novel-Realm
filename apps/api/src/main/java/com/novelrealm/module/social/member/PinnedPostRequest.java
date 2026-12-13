package com.novelrealm.module.social.member;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record PinnedPostRequest(@NotNull(message = "{SOCIAL_ID_REQUIRED}") @Positive(message = "{SOCIAL_ID_INVALID}") Long postId) {}
