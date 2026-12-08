package com.novelrealm.module.account.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.novelrealm.module.account.throttle.TooManyAttemptsException;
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
        when(registrationService.register(eq(new RegisterRequest("Alice", EMAIL, PASSWORD)), any())).thenReturn(OWN);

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
    void registerRefusesAnEmailLongerThanItsColumn() {
        String domain = String.join(".", "b".repeat(63), "c".repeat(63), "d".repeat(50), "e".repeat(20), "com");
        String email = "a".repeat(64) + "@" + domain;
        String body = "{\"pseudo\":\"Alice\",\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}";

        assertThat(mvc.post().uri("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().isLenientlyEqualTo("{\"errors\": {\"email\": \"L'email doit faire entre 3 et 255 caractères\"}}");
        verifyNoInteractions(registrationService);
    }

    @Test
    void registerWithAnEmailAlreadyUsedIsAConflict() {
        when(registrationService.register(any(), any())).thenThrow(new EmailAlreadyUsedException(EMAIL));

        assertThat(mvc.post().uri("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(REGISTRATION))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .isLenientlyEqualTo("{\"status\":409,\"message\":\"L'email alice@example.com est déjà utilisé\"}");
    }

    @Test
    void loginReturnsTheUserFieldsAtTheRootBesideTheToken() {
        when(authenticationService.login(eq(new LoginRequest(EMAIL, PASSWORD)), any(), any()))
                .thenReturn(new LoginResponse(OWN, "signed.token"));

        assertThat(mvc.post().uri("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(CREDENTIALS))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("{\"email\":\"alice@example.com\",\"token\":\"signed.token\"}")
                .doesNotHavePath("$.user");
    }

    @Test
    void loginWithWrongCredentialsIsUnauthorized() {
        when(authenticationService.login(any(), any(), any())).thenThrow(new InvalidCredentialsException());

        assertThat(mvc.post().uri("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(CREDENTIALS))
                .hasStatus(HttpStatus.UNAUTHORIZED)
                .bodyJson().isLenientlyEqualTo("{\"status\":401,\"message\":\"Email ou mot de passe incorrect\"}");
    }

    @Test
    void registerAcceptsAPasswordOfExactlyTheBytesBcryptHashes() {
        when(registrationService.register(any(), any())).thenReturn(OWN);

        assertThat(register("a".repeat(72))).hasStatus(HttpStatus.CREATED);
    }

    @Test
    void registerRefusesAPasswordLongerThanBcryptHashesInsteadOfFailing() {
        String tooLong = "{\"errors\": {\"password\": \"Le mot de passe est trop long : 72 caractères au plus, "
                + "moins avec des lettres accentuées\"}}";

        assertThat(register("a".repeat(100))).hasStatus(HttpStatus.BAD_REQUEST).bodyJson().isLenientlyEqualTo(tooLong);
        assertThat(register("é".repeat(40))).hasStatus(HttpStatus.BAD_REQUEST).bodyJson().isLenientlyEqualTo(tooLong);
        verifyNoInteractions(registrationService);
    }

    @Test
    void aSignInOverItsLimitAnswersTooManyRequestsWithTheDelay() {
        when(authenticationService.login(any(), any(), any()))
                .thenThrow(new TooManyAttemptsException(Duration.ofMinutes(14)));

        assertThat(mvc.post().uri("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(CREDENTIALS))
                .hasStatus(HttpStatus.TOO_MANY_REQUESTS)
                .hasHeader(HttpHeaders.RETRY_AFTER, "840")
                .bodyJson()
                .isLenientlyEqualTo("{\"status\":429,\"message\":\"Trop de tentatives. Réessayez dans 14 minutes.\"}");
    }

    @Test
    void logoutNeedsNoAuthenticationAndRevokesTheToken() {
        assertThat(mvc.post().uri("/api/auth/logout")).hasStatus(HttpStatus.NO_CONTENT);

        verify(tokenService).revoke(any(), any());
    }

    private MvcTestResult register(String password) {
        String body = "{\"pseudo\":\"Alice\",\"email\":\"" + EMAIL + "\",\"password\":\"" + password + "\"}";

        return mvc.post().uri("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body).exchange();
    }
}
