package com.novelrealm.module.account.auth;

import java.io.IOException;
import java.util.Objects;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Service;

import com.novelrealm.module.account.user.UserEntity;
import com.novelrealm.platform.security.TokenService;

/**
 * Ends a successful Google sign-in: signs in the account of the Google email, creating it on its first visit, then
 * sends the browser to the profile page of the web client.
 */
@Service
class GoogleSignInService implements AuthenticationSuccessHandler {

    static final String PROFILE_PATH = "/profil";

    private static final String EMAIL = "email";
    private static final String NAME = "name";
    private static final String PICTURE = "picture";

    private final RegistrationService registrationService;
    private final TokenService tokenService;
    private final String frontendUrl;

    GoogleSignInService(
            RegistrationService registrationService,
            TokenService tokenService,
            @Value("${app.frontend-url}") String frontendUrl) {
        this.registrationService = registrationService;
        this.tokenService = tokenService;
        this.frontendUrl = frontendUrl;
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication) throws IOException {
        // Google always names the email and the name of the account it signs in; the picture may be missing.
        OAuth2User googleUser = (OAuth2User) Objects.requireNonNull(authentication.getPrincipal());
        UserEntity user = registrationService.googleAccount(
                Objects.requireNonNull(googleUser.getAttribute(EMAIL)),
                Objects.requireNonNull(googleUser.getAttribute(NAME)),
                googleUser.getAttribute(PICTURE));
        tokenService.issue(user.getEmail(), response);

        response.sendRedirect(frontendUrl + PROFILE_PATH);
    }
}
