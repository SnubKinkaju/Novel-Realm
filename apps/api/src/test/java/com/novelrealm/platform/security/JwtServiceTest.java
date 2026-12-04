package com.novelrealm.platform.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;

class JwtServiceTest {

    private static final String EMAIL = "alice@example.com";
    private static final String SECRET = "a secret of at least thirty-two bytes";
    private static final long LIFETIME_SECONDS = 3600;

    private final JwtService service = jwtService(SECRET);

    @Test
    void aGeneratedTokenDecodesToItsEmailAndLifetime() {
        Jwt jwt = service.decode(service.generate(EMAIL));

        assertThat(jwt.getSubject()).isEqualTo(EMAIL);
        assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).hasSeconds(LIFETIME_SECONDS);
    }

    @Test
    void aTokenSignedWithAnotherSecretIsRefused() {
        String forged = jwtService("another secret of at least thirty-two bytes").generate(EMAIL);

        assertThatThrownBy(() -> service.decode(forged)).isInstanceOf(JwtException.class);
    }

    private static JwtService jwtService(String secret) {
        JwtProperties properties = new JwtProperties(secret, LIFETIME_SECONDS, "access_token", true, "None");
        JwtConfig config = new JwtConfig(properties);

        return new JwtService(config.jwtEncoder(), config.jwtDecoder(), properties);
    }
}
