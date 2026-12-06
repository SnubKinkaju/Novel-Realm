package com.novelrealm.module.social.moderation;

import jakarta.validation.constraints.Positive;

/** The chapter a misplaced spoiler is moved to, which veils it for the readers behind. */
public record PostChapterRequest(@Positive(message = "Identifiant invalide.") long chapterId) {}
