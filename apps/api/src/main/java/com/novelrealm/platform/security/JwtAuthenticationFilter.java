package com.novelrealm.platform.security;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authenticates each request from its JWT, read from the {@code Authorization: Bearer} header of the mobile client,
 * or else from the httpOnly cookie of the web client. The name of the authentication is the email, the subject of the
 * token.
 *
 * <p>A token past half its lifetime is renewed in the same response, so that an active user is never signed out and
 * only a whole lifetime of silence signs one out. Half its lifetime rather than every request, so that signing stays
 * rare and ordinary responses carry no needless {@code Set-Cookie}.
 */
@Component
class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final int HALVES = 2;

    private final JwtService jwtService;
    private final TokenService tokenService;
    private final String cookieName;

    JwtAuthenticationFilter(
            JwtService jwtService,
            TokenService tokenService,
            @Value("${app.jwt.cookie-name}") String cookieName) {
        this.jwtService = jwtService;
        this.tokenService = tokenService;
        this.cookieName = cookieName;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        boolean anonymous = SecurityContextHolder.getContext().getAuthentication() == null;

        if (anonymous) {
            resolveToken(request).ifPresent(token -> authenticate(token, request, response));
        }

        filterChain.doFilter(request, response);
    }

    /**
     * An invalid or expired token, or one whose session ended, leaves the request anonymous, which the security chain
     * answers with a 401, and is not renewed. The token of a deleted account marks the request for
     * {@link ApiEntryPointAdapter}, which says so in the body of that 401.
     */
    private void authenticate(String token, HttpServletRequest request, HttpServletResponse response) {
        try {
            Jwt jwt = jwtService.decode(token);
            UsernamePasswordAuthenticationToken authentication = UsernamePasswordAuthenticationToken
                    .authenticated(SessionJwtValidator.subjectOf(jwt), null, List.of());
            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authentication);

            // Before the rest of the chain: the headers must leave before the controller starts writing the body.
            slideExpiry(jwt, response);
        } catch (JwtException exception) {
            SecurityContextHolder.clearContext();

            if (SessionJwtValidator.accountDeleted(exception)) {
                request.setAttribute(ApiEntryPointAdapter.ACCOUNT_DELETED, true);
            }
        }
    }

    /** A token without issue or expiry time, which {@link JwtService} never issues, simply runs until it expires. */
    private void slideExpiry(Jwt jwt, HttpServletResponse response) {
        Instant issuedAt = jwt.getIssuedAt();
        Instant expiresAt = jwt.getExpiresAt();

        if (issuedAt == null || expiresAt == null) {
            return;
        }

        Instant halfLife = issuedAt.plus(Duration.between(issuedAt, expiresAt).dividedBy(HALVES));

        if (Instant.now().isAfter(halfLife)) {
            tokenService.renew(jwt, response);
        }
    }

    private Optional<String> resolveToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);

        if (header != null && header.startsWith(BEARER_PREFIX)) {
            return Optional.of(header.substring(BEARER_PREFIX.length()));
        }

        Cookie[] cookies = request.getCookies();

        if (cookies == null) {
            return Optional.empty();
        }

        return Arrays.stream(cookies)
                .filter(cookie -> cookieName.equals(cookie.getName()))
                .map(Cookie::getValue)
                .findFirst();
    }
}
