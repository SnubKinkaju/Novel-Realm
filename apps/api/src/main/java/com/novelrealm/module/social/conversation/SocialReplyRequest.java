package com.novelrealm.module.social.conversation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SocialReplyRequest(@NotBlank(message = "Renseignez votre réponse.") @Size(max = 2000, message = "Texte trop long.") String body) {}
