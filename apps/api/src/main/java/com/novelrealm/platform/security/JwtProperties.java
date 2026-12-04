package com.novelrealm.platform.security;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The settings of the tokens, {@code app.jwt}: the HS256 secret (at least 32 bytes), the lifetime of a token, and the
 * cookie that carries it to the web client.
 */
@ConfigurationProperties(prefix = "app.jwt")
record JwtProperties(
        String secret,
        long expirationSeconds,
        String cookieName,
        boolean cookieSecure,
        String cookieSameSite
) {

    Duration lifetime() {
        return Duration.ofSeconds(expirationSeconds);
    }
}
