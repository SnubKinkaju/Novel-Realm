package com.novelrealm.module.account.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.novelrealm.module.account.admin.AdminAccessService;
import com.novelrealm.module.account.throttle.AttemptThrottleService;
import com.novelrealm.module.account.user.AuthProviderType;
import com.novelrealm.module.account.user.UserEntity;
import com.novelrealm.module.account.user.UserRepository;
import com.novelrealm.platform.security.TokenService;

class AuthenticationServiceTest {

    private static final String EMAIL = "alice@example.com";
    private static final String PASSWORD = "correct horse";
    private static final String HASH = "hashed";
    private static final String UNKNOWN_ACCOUNT_HASH = "hash of no account";
    private static final String TOKEN = "signed.token.value";

    private final UserRepository userRepository = mock(UserRepository.class);
    private final PasswordEncoder passwordEncoder = passwordEncoder();
    private final TokenService tokenService = mock(TokenService.class);
    private final AdminAccessService adminAccessService = mock(AdminAccessService.class);
    private final AttemptThrottleService throttle = mock(AttemptThrottleService.class);
    private final AuthenticationService service =
            new AuthenticationService(userRepository, passwordEncoder, tokenService, adminAccessService, throttle);

    private final MockHttpServletRequest client = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @Test
    void loginIssuesTheTokenAndReturnsItWithTheOwnViewOfTheUser() {
        UserEntity user = new UserEntity("Alice", EMAIL, HASH, AuthProviderType.LOCAL);
        ReflectionTestUtils.setField(user, "id", 1L);
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(PASSWORD, HASH)).thenReturn(true);
        when(tokenService.issue(EMAIL, response)).thenReturn(TOKEN);
        when(adminAccessService.isAdmin(EMAIL)).thenReturn(true);

        LoginResponse login = service.login(new LoginRequest(EMAIL, PASSWORD), client, response);

        assertThat(login.token()).isEqualTo(TOKEN);
        assertThat(login.user().id()).isEqualTo(1L);
        assertThat(login.user().email()).isEqualTo(EMAIL);
        assertThat(login.user().admin()).isTrue();
        verify(throttle).loginSucceeded(EMAIL);
    }

    @Test
    void loginLooksTheAccountUpWhateverCaseTheMemberTypes() {
        UserEntity user = new UserEntity("Alice", EMAIL, HASH, AuthProviderType.LOCAL);
        ReflectionTestUtils.setField(user, "id", 1L);
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(PASSWORD, HASH)).thenReturn(true);
        when(tokenService.issue(EMAIL, response)).thenReturn(TOKEN);

        LoginResponse login = service.login(new LoginRequest(" ALICE@example.com ", PASSWORD), client, response);

        assertThat(login.token()).isEqualTo(TOKEN);
        verify(throttle).requireLoginAllowed(client, EMAIL);
    }

    @Test
    void loginRefusesAnUnknownEmailAWrongPasswordAndAGoogleAccount() {
        when(userRepository.findByEmail("nobody@example.com")).thenReturn(Optional.empty());
        when(userRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(new UserEntity("Alice", EMAIL, HASH, AuthProviderType.LOCAL)));
        when(userRepository.findByEmail("google@example.com"))
                .thenReturn(Optional.of(new UserEntity("Google", "google@example.com", null, AuthProviderType.GOOGLE)));

        assertThatThrownBy(() -> service.login(new LoginRequest("nobody@example.com", PASSWORD), client, response))
                .isInstanceOf(InvalidCredentialsException.class)
                .extracting(exception -> ((InvalidCredentialsException) exception).code().name())
                .isEqualTo("INVALID_CREDENTIALS");
        assertThatThrownBy(() -> service.login(new LoginRequest(EMAIL, "wrong"), client, response))
                .isInstanceOf(InvalidCredentialsException.class);
        assertThatThrownBy(() -> service.login(new LoginRequest("google@example.com", PASSWORD), client, response))
                .isInstanceOf(InvalidCredentialsException.class);
        verifyNoInteractions(tokenService);
        verify(throttle).requireLoginAllowed(client, "nobody@example.com");
        verify(throttle).requireLoginAllowed(client, EMAIL);
        verify(throttle).requireLoginAllowed(client, "google@example.com");
        verify(throttle, never()).loginSucceeded(anyString());
    }

    @Test
    void anUnknownEmailIsCheckedAgainstAHashLikeAWrongPasswordSoThatItsTimingTellsNothing() {
        when(userRepository.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login(new LoginRequest("nobody@example.com", PASSWORD), client, response))
                .isInstanceOf(InvalidCredentialsException.class);
        verify(passwordEncoder).matches(PASSWORD, UNKNOWN_ACCOUNT_HASH);
    }

    @Test
    void aSignInRefusedByTheThrottleChecksNoPassword() {
        RuntimeException refused = new IllegalStateException("over the limit");
        doThrow(refused).when(throttle).requireLoginAllowed(client, EMAIL);

        assertThatThrownBy(() -> service.login(new LoginRequest(EMAIL, PASSWORD), client, response)).isSameAs(refused);
        verify(passwordEncoder, never()).matches(anyString(), anyString());
        verifyNoInteractions(tokenService);
    }

    private static PasswordEncoder passwordEncoder() {
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        when(encoder.encode(anyString())).thenReturn(UNKNOWN_ACCOUNT_HASH);

        return encoder;
    }
}
