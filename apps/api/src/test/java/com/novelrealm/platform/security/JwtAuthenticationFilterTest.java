package com.novelrealm.platform.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidationException;

class JwtAuthenticationFilterTest {

    private static final String EMAIL = "alice@example.com";
    private static final String TOKEN = "signed.token.value";
    private static final String COOKIE = "access_token";
    private static final Duration LIFETIME = Duration.ofHours(4);

    private final JwtService jwtService = mock(JwtService.class);
    private final TokenService tokenService = mock(TokenService.class);
    private final JwtAuthenticationFilter filter =
            new JwtAuthenticationFilter(jwtService, tokenService, COOKIE);

    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final MockFilterChain chain = new MockFilterChain();

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void aBearerTokenAuthenticatesTheRequestUnderItsEmail() throws ServletException, IOException {
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN);
        when(jwtService.decode(TOKEN)).thenReturn(token(Instant.now()));

        filter.doFilter(request, response, chain);

        assertThat(Objects.requireNonNull(signedIn()).getName()).isEqualTo(EMAIL);
        assertThat(chain.getRequest()).isSameAs(request);
        verify(tokenService, never()).renew(any(), any());
    }

    @Test
    void theCookieAuthenticatesTheRequestWithoutAHeader() throws ServletException, IOException {
        request.setCookies(new Cookie("other", "x"), new Cookie(COOKIE, TOKEN));
        when(jwtService.decode(TOKEN)).thenReturn(token(Instant.now()));

        filter.doFilter(request, response, chain);

        assertThat(Objects.requireNonNull(signedIn()).getName()).isEqualTo(EMAIL);
    }

    @Test
    void aTokenPastHalfItsLifetimeIsRenewed() throws ServletException, IOException {
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN);
        Jwt pastHalfLife = token(Instant.now().minus(Duration.ofHours(3)));
        when(jwtService.decode(TOKEN)).thenReturn(pastHalfLife);

        filter.doFilter(request, response, chain);

        verify(tokenService).renew(pastHalfLife, response);
    }

    @Test
    void anInvalidTokenLeavesTheRequestAnonymous() throws ServletException, IOException {
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN);
        when(jwtService.decode(TOKEN)).thenThrow(new BadJwtException("expired"));

        filter.doFilter(request, response, chain);

        assertThat(signedIn()).isNull();
        assertThat(chain.getRequest()).isSameAs(request);
        assertThat(request.getAttribute(ApiEntryPointAdapter.ACCOUNT_DELETED)).isNull();
    }

    @Test
    void theTokenOfADeletedAccountMarksTheRequestForTheEntryPoint() throws ServletException, IOException {
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN);
        OAuth2Error deleted = new SessionJwtValidator(subject -> Optional.empty())
                .validate(token(Instant.now())).getErrors().iterator().next();
        when(jwtService.decode(TOKEN)).thenThrow(new JwtValidationException("refused", List.of(deleted)));

        filter.doFilter(request, response, chain);

        assertThat(signedIn()).isNull();
        assertThat(request.getAttribute(ApiEntryPointAdapter.ACCOUNT_DELETED)).isEqualTo(true);
    }

    private static @Nullable Authentication signedIn() {
        return SecurityContextHolder.getContext().getAuthentication();
    }

    private static Jwt token(Instant issuedAt) {
        return Jwt.withTokenValue(TOKEN)
                .header("alg", "HS256")
                .subject(EMAIL)
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plus(LIFETIME))
                .build();
    }
}
