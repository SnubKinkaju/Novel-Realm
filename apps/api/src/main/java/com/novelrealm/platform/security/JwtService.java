package com.novelrealm.platform.security;

import java.time.Duration;
import java.time.Instant;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/**
 * Issues and validates the tokens of the API. The subject of a token is the user's email, which is what
 * {@code authentication.getName()} gives every controller.
 */
@Service
public class JwtService {

    private final JwtEncoder encoder;
    private final JwtDecoder decoder;
    private final Duration lifetime;

    JwtService(JwtEncoder encoder, JwtDecoder decoder, JwtProperties properties) {
        this.encoder = encoder;
        this.decoder = decoder;
        this.lifetime = properties.lifetime();
    }

    /**
     * {@code sessionsValidFrom} is the moment the sessions of the account started, which the token must still match to
     * stay valid.
     */
    String generate(String email, Instant sessionsValidFrom) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(email)
                .issuedAt(now)
                .expiresAt(now.plus(lifetime))
                .claim(SessionJwtValidator.SESSIONS_CLAIM, SessionJwtValidator.claimOf(sessionsValidFrom))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();

        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    /**
     * The whole token once its signature, its expiry and its session are checked: the sliding renewal needs its issue
     * and expiry times, not only its subject.
     *
     * @throws org.springframework.security.oauth2.jwt.JwtException when the token is invalid, expired, or its session
     *     ended (see {@link SessionJwtValidator})
     */
    Jwt decode(String token) {
        return decoder.decode(token);
    }
}
