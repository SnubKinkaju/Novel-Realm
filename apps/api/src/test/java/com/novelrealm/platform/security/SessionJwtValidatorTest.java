package com.novelrealm.platform.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidationException;

class SessionJwtValidatorTest {

    private static final String EMAIL = "alice@example.com";
    private static final Instant PASSWORD_CHANGED = Instant.parse("2026-12-06T12:00:00.700Z");

    private final Map<String, Instant> accounts = Map.of(EMAIL, PASSWORD_CHANGED);
    private final SessionJwtValidator validator =
            new SessionJwtValidator(subject -> Optional.ofNullable(accounts.get(subject)));

    @Test
    void aTokenIssuedBeforeItsAccountEndedItsSessionsIsRefused() {
        assertThat(validator.validate(token(EMAIL, Instant.parse("2026-12-06T11:59:59Z"))).hasErrors()).isTrue();
    }

    @Test
    void aTokenIssuedInTheSecondOfTheChangeOrAfterIsAccepted() {
        assertThat(validator.validate(token(EMAIL, Instant.parse("2026-12-06T12:00:00Z"))).hasErrors()).isFalse();
        assertThat(validator.validate(token(EMAIL, Instant.parse("2026-12-07T08:00:00Z"))).hasErrors()).isFalse();
    }

    @Test
    void aTokenStampedWithTheSessionsTheAccountHoldsIsAccepted() {
        Jwt token = stamped(token(EMAIL, Instant.parse("2026-12-06T12:00:00Z")), PASSWORD_CHANGED);

        assertThat(validator.validate(token).hasErrors()).isFalse();
    }

    @Test
    void aTokenStampedWithEarlierSessionsIsRefusedEvenIssuedInTheSecondOfTheChange() {
        Instant earlier = Instant.parse("2026-11-01T08:00:00.250Z");
        Jwt renewedJustBefore = stamped(token(EMAIL, Instant.parse("2026-12-06T12:00:00Z")), earlier);

        assertThat(validator.validate(renewedJustBefore).hasErrors()).isTrue();
    }

    @Test
    void theStampIsComparedAtTheMicrosecondTheDatabaseKeeps() {
        SessionJwtValidator nanos = new SessionJwtValidator(
                subject -> Optional.of(Instant.parse("2026-12-06T12:00:00.123456789Z")));
        Jwt token = stamped(token(EMAIL, Instant.parse("2026-12-06T12:00:01Z")),
                Instant.parse("2026-12-06T12:00:00.123456Z"));

        assertThat(nanos.validate(token).hasErrors()).isFalse();
    }

    @Test
    void theTokenOfAnAddressNoAccountHoldsIsRefusedAsTheTokenOfADeletedAccount() {
        Jwt orphan = token("gone@example.com", Instant.parse("2026-12-07T08:00:00Z"));
        OAuth2TokenValidatorResult result = validator.validate(orphan);

        assertThat(result.hasErrors()).isTrue();
        assertThat(SessionJwtValidator.accountDeleted(refusal(result))).isTrue();
    }

    @Test
    void aSessionEndedByItsAccountIsNotTakenForADeletedAccount() {
        OAuth2TokenValidatorResult result = validator.validate(token(EMAIL, Instant.parse("2026-12-06T11:59:59Z")));

        assertThat(SessionJwtValidator.accountDeleted(refusal(result))).isFalse();
        assertThat(SessionJwtValidator.accountDeleted(new BadJwtException("malformed"))).isFalse();
    }

    private static JwtValidationException refusal(OAuth2TokenValidatorResult result) {
        return new JwtValidationException("refused", result.getErrors());
    }

    private static Jwt stamped(Jwt token, Instant sessionsValidFrom) {
        return Jwt.withTokenValue(token.getTokenValue())
                .headers(headers -> headers.putAll(token.getHeaders()))
                .claims(claims -> claims.putAll(token.getClaims()))
                .claim(SessionJwtValidator.SESSIONS_CLAIM, SessionJwtValidator.claimOf(sessionsValidFrom))
                .build();
    }

    private static Jwt token(String subject, Instant issuedAt) {
        return Jwt.withTokenValue("token")
                .header("alg", "HS256")
                .subject(subject)
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plusSeconds(3600))
                .build();
    }
}
