package com.novelrealm.module.account.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.novelrealm.module.account.user.AuthProviderType;
import com.novelrealm.module.account.user.UserResponse;
import com.novelrealm.platform.security.JwtService;
import com.novelrealm.platform.security.SecurityConfig;
import com.novelrealm.platform.security.TokenService;

@WebMvcTest(AuthController.class)
@Import(SecurityConfig.class)
class AuthControllerTest {

    private static final String EMAIL = "alice@example.com";
    private static final String PASSWORD = "correct horse";
    private static final String CREDENTIALS = "{\"email\":\"" + EMAIL + "\",\"password\":\"" + PASSWORD + "\"}";
    private static final String REGISTRATION =
            "{\"pseudo\":\"Alice\",\"email\":\"" + EMAIL + "\",\"password\":\"" + PASSWORD + "\"}";
    private static final UserResponse OWN = new UserResponse(
            1L, "Alice", EMAIL, null, null, null, AuthProviderType.LOCAL, null, Instant.parse("2026-01-01T00:00:00Z"),
            false);

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private RegistrationService registrationService;

    @MockitoBean
    private AuthenticationService authenticationService;

    @MockitoBean
    private TokenService tokenService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private AuthenticationSuccessHandler googleSignIn;

    @Test
    void registerCreatesTheAccount() {
        when(registrationService.register(new RegisterRequest("Alice", EMAIL, PASSWORD))).thenReturn(OWN);

        assertThat(mvc.post().uri("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(REGISTRATION))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson().isLenientlyEqualTo("{\"pseudo\":\"Alice\",\"email\":\"alice@example.com\"}");
    }

    @Test
    void registerAnswersTheMessageOfEachInvalidField() {
        String body = "{\"pseudo\":\"Al\",\"email\":\"not an email\",\"password\":\"short\"}";

        assertThat(mvc.post().uri("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().isLenientlyEqualTo("""
                        {"errors": {
                          "pseudo": "Le pseudo doit faire entre 3 et 30 caractères",
                          "email": "L'email n'est pas valide",
                          "password": "Le mot de passe doit faire au moins 8 caractères"
                        }}""");
        verifyNoInteractions(registrationService);
    }

    @Test
    void registerWithAnEmailAlreadyUsedIsAConflict() {
        when(registrationService.register(any())).thenThrow(new EmailAlreadyUsedException(EMAIL));

        assertThat(mvc.post().uri("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(REGISTRATION))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .isLenientlyEqualTo("{\"status\":409,\"message\":\"L'email alice@example.com est déjà utilisé\"}");
    }

    @Test
    void loginReturnsTheUserFieldsAtTheRootBesideTheToken() {
        when(authenticationService.login(eq(new LoginRequest(EMAIL, PASSWORD)), any()))
                .thenReturn(new LoginResponse(OWN, "signed.token"));

        assertThat(mvc.post().uri("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(CREDENTIALS))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("{\"email\":\"alice@example.com\",\"token\":\"signed.token\"}")
                .doesNotHavePath("$.user");
    }

    @Test
    void loginWithWrongCredentialsIsUnauthorized() {
        when(authenticationService.login(any(), any())).thenThrow(new InvalidCredentialsException());

        assertThat(mvc.post().uri("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(CREDENTIALS))
                .hasStatus(HttpStatus.UNAUTHORIZED)
                .bodyJson().isLenientlyEqualTo("{\"status\":401,\"message\":\"Email ou mot de passe incorrect\"}");
    }

    @Test
    void logoutNeedsNoAuthenticationAndRevokesTheToken() {
        assertThat(mvc.post().uri("/api/auth/logout")).hasStatus(HttpStatus.NO_CONTENT);

        verify(tokenService).revoke(any(), any());
    }
}
