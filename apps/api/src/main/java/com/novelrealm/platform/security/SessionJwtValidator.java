package com.novelrealm.platform.security;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Refuses a token whose account is gone or ended its sessions after the token was issued.
 *
 * <p>A token carries, in {@value #SESSIONS_CLAIM}, the moment its account's sessions started when it was issued, and
 * stays valid while the account keeps that moment. Its issue time could not decide it: it counts whole seconds, so a
 * token renewed in the second of a password change, before the change was saved, would outlive it. A token issued
 * before the claim existed has only its issue time, compared at the second.
 */
class SessionJwtValidator implements OAuth2TokenValidator<Jwt> {

    static final String SESSIONS_CLAIM = "sessions_valid_from";

    private static final OAuth2Error ENDED_SESSION =
            new OAuth2Error(OAuth2ErrorCodes.INVALID_TOKEN, "The session of this token has ended", null);

    private final SessionValidityPort sessions;

    SessionJwtValidator(SessionValidityPort sessions) {
        this.sessions = sessions;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        Instant issuedAt = jwt.getIssuedAt();
        String subject = jwt.getSubject();

        if (issuedAt == null || subject == null) {
            return OAuth2TokenValidatorResult.failure(ENDED_SESSION);
        }

        boolean current = sessions.sessionsValidFrom(subject)
                .map(validFrom -> isCurrent(jwt, issuedAt, validFrom))
                .orElse(false);

        return current ? OAuth2TokenValidatorResult.success() : OAuth2TokenValidatorResult.failure(ENDED_SESSION);
    }

    /** The value of {@value #SESSIONS_CLAIM}, in microseconds, the precision the database keeps. */
    static long claimOf(Instant sessionsValidFrom) {
        return ChronoUnit.MICROS.between(Instant.EPOCH, sessionsValidFrom);
    }

    /** The subject of a token this validator accepted, which it refuses without one. */
    static String subjectOf(Jwt jwt) {
        return Objects.requireNonNull(jwt.getSubject());
    }

    /** Empty for a token issued before the claim existed. */
    static Optional<Instant> sessionsValidFromOf(Jwt jwt) {
        Object claim = jwt.getClaims().get(SESSIONS_CLAIM);

        return claim instanceof Number micros
                ? Optional.of(Instant.EPOCH.plus(micros.longValue(), ChronoUnit.MICROS))
                : Optional.empty();
    }

    private static boolean isCurrent(Jwt jwt, Instant issuedAt, Instant validFrom) {
        return sessionsValidFromOf(jwt)
                .map(stamped -> stamped.equals(validFrom.truncatedTo(ChronoUnit.MICROS)))
                .orElseGet(() -> !issuedAt.isBefore(validFrom.truncatedTo(ChronoUnit.SECONDS)));
    }
}
