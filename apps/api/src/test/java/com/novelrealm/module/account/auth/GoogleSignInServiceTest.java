package com.novelrealm.module.account.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;

import com.novelrealm.module.account.user.AuthProviderType;
import com.novelrealm.module.account.user.UserEntity;
import com.novelrealm.platform.security.TokenService;

class GoogleSignInServiceTest {

    private static final String EMAIL = "alice@example.com";

    private final RegistrationService registrationService = mock(RegistrationService.class);
    private final TokenService tokenService = mock(TokenService.class);
    private final GoogleSignInService service =
            new GoogleSignInService(registrationService, tokenService, "https://novel.example");

    @Test
    void aGoogleSignInIssuesTheTokenOfTheAccountAndOpensTheProfile() throws IOException {
        DefaultOAuth2User googleUser = new DefaultOAuth2User(
                List.of(), Map.of("email", EMAIL, "name", "Alice", "picture", "https://picture"), "email");
        when(registrationService.googleAccount(EMAIL, "Alice", "https://picture"))
                .thenReturn(new UserEntity("Alice", EMAIL, null, AuthProviderType.GOOGLE));
        MockHttpServletResponse response = new MockHttpServletResponse();

        service.onAuthenticationSuccess(
                new MockHttpServletRequest(), response, new TestingAuthenticationToken(googleUser, null));

        verify(tokenService).issue(EMAIL, response);
        assertThat(response.getRedirectedUrl()).isEqualTo("https://novel.example" + GoogleSignInService.PROFILE_PATH);
    }
}
