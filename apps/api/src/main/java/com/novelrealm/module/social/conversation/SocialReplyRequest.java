package com.novelrealm.module.social.conversation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SocialReplyRequest(@NotBlank(message = "{REPLY_REQUIRED}") @Size(max = 2000, message = "{SOCIAL_TEXT_TOO_LONG}") String body) {}
