package com.novelrealm.module.social.member;

import java.util.List;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

import com.novelrealm.module.social.member.SocialPreferencesResponse.SpoilerMode;

/**
 * An omitted field keeps its current value. An empty selection clears it, and so does an empty accent, which gives the
 * profile the colours of its banner; {@code none} keeps the app's own colours.
 */
public record SocialPreferencesRequest(
        @Nullable Boolean privateProfile,
        @Nullable Boolean shareLibrary,
        @Nullable List<@NotNull(message = "Identifiant obligatoire.") @Positive(message = "Identifiant invalide.") Long> sharedShelfIds,
        @Nullable @Size(max = 3, message = "Choisissez trois romans au maximum.")
        List<@NotNull(message = "Identifiant obligatoire.") @Positive(message = "Identifiant invalide.") Long> showcaseNovelIds,
        @Nullable Boolean showComments,
        @Nullable Boolean showStats,
        @Nullable @Pattern(regexp = "|none|crimson|ember|amber|emerald|azure|violet", message = "Couleur inconnue.") String accent,
        @Nullable SpoilerMode spoilers) {}
