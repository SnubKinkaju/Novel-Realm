package com.novelrealm.platform.security;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidationException;

/**
 * Refuses a token whose account is gone or ended its sessions after the token was issued, and tells the two apart: a
 * device whose account was deleted elsewhere forgets what it kept of it, where an ended session only signs it out.
 *
 * <p>A token carries, in {@value #SESSIONS_CLAIM}, the moment its account's sessions started when it was issued, and
 * stays valid while the account keeps that moment. Its issue time could not decide it: it counts whole seconds, so a
 * token renewed in the second of a password change, before the change was saved, would outlive it. A token issued
 * before the claim existed has only its issue time, compared at the second.
 */
class SessionJwtValidator implements OAuth2TokenValidator<Jwt> {

    static final String SESSIONS_CLAIM = "sessions_valid_from";

    private static final String ACCOUNT_DELETED = "account_deleted";
    private static final OAuth2Error ENDED_SESSION =
            new OAuth2Error(OAuth2ErrorCodes.INVALID_TOKEN, "The session of this token has ended", null);
    private static final OAuth2Error DELETED_ACCOUNT =
            new OAuth2Error(ACCOUNT_DELETED, "No account holds the subject of this token", null);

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

        Optional<Instant> validFrom = sessions.sessionsValidFrom(subject);

        if (validFrom.isEmpty()) {
            return OAuth2TokenValidatorResult.failure(DELETED_ACCOUNT);
        }

        return isCurrent(jwt, issuedAt, validFrom.get())
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(ENDED_SESSION);
    }

    /** Whether {@code failure} refused a token because no account holds its subject any more. */
    static boolean accountDeleted(JwtException failure) {
        Stream<OAuth2Error> errors = failure instanceof JwtValidationException invalid
                ? invalid.getErrors().stream()
                : Stream.empty();

        return errors.anyMatch(error -> ACCOUNT_DELETED.equals(error.getErrorCode()));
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
