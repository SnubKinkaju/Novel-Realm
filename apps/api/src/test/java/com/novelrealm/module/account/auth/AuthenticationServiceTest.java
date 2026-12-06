package com.novelrealm.module.account.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.novelrealm.module.account.admin.AdminAccessService;
import com.novelrealm.module.account.user.AuthProviderType;
import com.novelrealm.module.account.user.UserEntity;
import com.novelrealm.module.account.user.UserRepository;
import com.novelrealm.platform.security.TokenService;

class AuthenticationServiceTest {

    private static final String EMAIL = "alice@example.com";
    private static final String PASSWORD = "correct horse";
    private static final String HASH = "hashed";
    private static final String TOKEN = "signed.token.value";

    private final UserRepository userRepository = mock(UserRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final TokenService tokenService = mock(TokenService.class);
    private final AdminAccessService adminAccessService = mock(AdminAccessService.class);
    private final AuthenticationService service =
            new AuthenticationService(userRepository, passwordEncoder, tokenService, adminAccessService);

    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @Test
    void loginIssuesTheTokenAndReturnsItWithTheOwnViewOfTheUser() {
        UserEntity user = new UserEntity("Alice", EMAIL, HASH, AuthProviderType.LOCAL);
        ReflectionTestUtils.setField(user, "id", 1L);
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(PASSWORD, HASH)).thenReturn(true);
        when(tokenService.issue(EMAIL, response)).thenReturn(TOKEN);
        when(adminAccessService.isAdmin(EMAIL)).thenReturn(true);

        LoginResponse login = service.login(new LoginRequest(EMAIL, PASSWORD), response);

        assertThat(login.token()).isEqualTo(TOKEN);
        assertThat(login.user().id()).isEqualTo(1L);
        assertThat(login.user().email()).isEqualTo(EMAIL);
        assertThat(login.user().admin()).isTrue();
    }

    @Test
    void loginLooksTheAccountUpWhateverCaseTheMemberTypes() {
        UserEntity user = new UserEntity("Alice", EMAIL, HASH, AuthProviderType.LOCAL);
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(PASSWORD, HASH)).thenReturn(true);
        when(tokenService.issue(EMAIL, response)).thenReturn(TOKEN);

        LoginResponse login = service.login(new LoginRequest(" ALICE@example.com ", PASSWORD), response);

        assertThat(login.token()).isEqualTo(TOKEN);
    }

    @Test
    void loginRefusesAnUnknownEmailAWrongPasswordAndAGoogleAccount() {
        when(userRepository.findByEmail("nobody@example.com")).thenReturn(Optional.empty());
        when(userRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(new UserEntity("Alice", EMAIL, HASH, AuthProviderType.LOCAL)));
        when(userRepository.findByEmail("google@example.com"))
                .thenReturn(Optional.of(new UserEntity("Google", "google@example.com", null, AuthProviderType.GOOGLE)));

        assertThatThrownBy(() -> service.login(new LoginRequest("nobody@example.com", PASSWORD), response))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Email ou mot de passe incorrect");
        assertThatThrownBy(() -> service.login(new LoginRequest(EMAIL, "wrong"), response))
                .isInstanceOf(InvalidCredentialsException.class);
        assertThatThrownBy(() -> service.login(new LoginRequest("google@example.com", PASSWORD), response))
                .isInstanceOf(InvalidCredentialsException.class);
        verifyNoInteractions(tokenService);
    }
}
