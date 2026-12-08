package com.novelrealm.module.social.member;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record PinnedPostRequest(@NotNull(message = "Identifiant obligatoire.") @Positive(message = "Identifiant invalide.") Long postId) {}
