package com.novelrealm.module.account.user;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * A user as the clients show it. The public view of another user carries neither the email, language, preferences nor the
 * administrator flag: only the user's own view does. {@code admin} drives the administration link of the clients; it is
 * named without the {@code is} prefix so that Jackson serializes it under that same name.
 */
public record UserResponse(
        Long id,
        String pseudo,
        @Nullable String email,
        @Nullable String language,
        @Nullable String bio,
        @Nullable String avatarUrl,
        @Nullable String bannerUrl,
        AuthProviderType provider,
        @Nullable JsonNode preferences,
        Instant createdAt,
        boolean admin
) {

    public static UserResponse own(UserEntity user, boolean admin) {
        return new UserResponse(
                user.getId(),
                user.getPseudo(),
                user.getEmail(),
                user.getLanguage(),
                user.getBio(),
                user.getAvatarUrl(),
                user.getBannerUrl(),
                user.getProvider(),
                parsePreferences(user.getPreferences()),
                user.getCreatedAt(),
                admin);
    }

    static UserResponse publicView(UserEntity user) {
        return new UserResponse(
                user.getId(),
                user.getPseudo(),
                null,
                null,
                user.getBio(),
                user.getAvatarUrl(),
                user.getBannerUrl(),
                user.getProvider(),
                null,
                user.getCreatedAt(),
                false);
    }

    /** Corrupted preferences are left out rather than failing the user's own profile. */
    private static @Nullable JsonNode parsePreferences(@Nullable String preferences) {
        if (preferences == null || preferences.isBlank()) {
            return null;
        }

        try {
            return JsonMapper.shared().readTree(preferences);
        } catch (JacksonException exception) {
            return null;
        }
    }
}
