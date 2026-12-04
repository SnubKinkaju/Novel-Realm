package com.novelrealm.platform.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;

class TokenServiceTest {

    private static final String EMAIL = "alice@example.com";
    private static final String TOKEN = "signed.token.value";

    private final JwtService jwtService = mock(JwtService.class);
    private final TokenService service =
            new TokenService(jwtService, new JwtProperties("secret", 3600, "access_token", true, "None"));

    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @Test
    void issueSetsTheTokenCookieAndReturnsTheToken() {
        when(jwtService.generate(EMAIL)).thenReturn(TOKEN);

        String token = service.issue(EMAIL, response);

        assertThat(token).isEqualTo(TOKEN);
        assertThat(response.getHeader(HttpHeaders.SET_COOKIE))
                .contains("access_token=" + TOKEN, "Max-Age=3600", "Path=/", "Secure", "HttpOnly", "SameSite=None");
    }

    @Test
    void refreshSendsTheNewTokenInTheCookieAndTheHeader() {
        when(jwtService.generate(EMAIL)).thenReturn(TOKEN);

        service.refresh(EMAIL, response);

        assertThat(response.getHeader(TokenService.REFRESHED_TOKEN_HEADER)).isEqualTo(TOKEN);
        assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).contains("access_token=" + TOKEN);
    }

    @Test
    void revokeExpiresTheCookieAndInvalidatesTheSession() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpSession session = new MockHttpSession();
        request.setSession(session);

        service.revoke(request, response);

        assertThat(session.isInvalid()).isTrue();
        assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).contains("access_token=;", "Max-Age=0");
    }
}
