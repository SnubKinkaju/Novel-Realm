package com.novelrealm.platform.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;

class JwtServiceTest {

    private static final String EMAIL = "alice@example.com";
    private static final String SECRET = "a secret of at least thirty-two bytes";
    private static final long LIFETIME_SECONDS = 3600;

    private final JwtService service = jwtService(SECRET, subject -> Optional.of(Instant.EPOCH));

    @Test
    void aGeneratedTokenDecodesToItsEmailAndLifetime() {
        Jwt jwt = service.decode(service.generate(EMAIL, Instant.EPOCH));

        assertThat(jwt.getSubject()).isEqualTo(EMAIL);
        assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).hasSeconds(LIFETIME_SECONDS);
    }

    @Test
    void aTokenSignedWithAnotherSecretIsRefused() {
        String forged = jwtService("another secret of at least thirty-two bytes", subject -> Optional.of(Instant.EPOCH))
                .generate(EMAIL, Instant.EPOCH);

        assertThatThrownBy(() -> service.decode(forged)).isInstanceOf(JwtException.class);
    }

    @Test
    void aTokenWhoseAccountEndedItsSessionsSinceIsRefused() {
        String token = service.generate(EMAIL, Instant.EPOCH);
        JwtService afterAPasswordChange = jwtService(SECRET, subject -> Optional.of(Instant.now().plusSeconds(5)));
        JwtService afterADeletion = jwtService(SECRET, subject -> Optional.empty());

        assertThatThrownBy(() -> afterAPasswordChange.decode(token)).isInstanceOf(JwtException.class);
        assertThatThrownBy(() -> afterADeletion.decode(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void aTokenIssuedInTheSecondOfAPasswordChangeButBeforeItIsRefused() {
        Instant before = Instant.parse("2026-12-06T12:00:00.100Z");
        String token = jwtService(SECRET, subject -> Optional.of(before)).generate(EMAIL, before);
        Instant changed = Instant.now();
        JwtService afterTheChange = jwtService(SECRET, subject -> Optional.of(changed));

        assertThat(jwtService(SECRET, subject -> Optional.of(before)).decode(token).getSubject()).isEqualTo(EMAIL);
        assertThatThrownBy(() -> afterTheChange.decode(token)).isInstanceOf(JwtException.class);
    }

    private static JwtService jwtService(String secret, SessionValidityPort sessions) {
        JwtProperties properties = new JwtProperties(secret, LIFETIME_SECONDS, "access_token", true, "None");
        JwtConfig config = new JwtConfig(properties);

        return new JwtService(config.jwtEncoder(), config.jwtDecoder(sessions), properties);
    }
}
