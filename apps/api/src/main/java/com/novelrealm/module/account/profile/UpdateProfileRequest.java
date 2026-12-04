package com.novelrealm.module.account.profile;

import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/**
 * The body of {@code PATCH /api/users/me}, a partial update: an absent field is left as it is, an empty bio clears the
 * bio. {@code preferences} is an opaque JSON object of the clients (accent, reader settings): absent leaves them, an
 * explicit {@code null} clears them.
 */
record UpdateProfileRequest(
        @Size(min = 3, max = 30, message = "Le pseudo doit faire entre 3 et 30 caractères")
        @Nullable String pseudo,

        @Size(max = 280, message = "La bio est limitée à 280 caractères")
        @Nullable String bio,

        @Nullable JsonNode preferences
) {}
