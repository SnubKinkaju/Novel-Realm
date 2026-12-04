package com.novelrealm.module.account.auth;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

import com.novelrealm.module.account.user.UserResponse;

/**
 * The answer to a sign-in. The fields of the user sit at the root of the JSON, where the web client reads them, and
 * {@code token} is the bearer token of the mobile client; the web client relies on the httpOnly cookie instead.
 * {@link JsonUnwrapped} on a record holds because this response is only ever serialized, never read back.
 */
record LoginResponse(
        @JsonUnwrapped UserResponse user,
        String token
) {}
