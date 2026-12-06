package com.novelrealm.module.account.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mail.MailSendException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.novelrealm.module.account.admin.AdminAccessService;
import com.novelrealm.module.account.user.AuthProviderType;
import com.novelrealm.module.account.user.UserEntity;
import com.novelrealm.module.account.user.UserRepository;
import com.novelrealm.module.account.user.UserResponse;

class RegistrationServiceTest {

    private static final String EMAIL = "alice@example.com";
    private static final String PASSWORD = "correct horse";
    private static final String HASH = "hashed";
    private static final String PICTURE = "https://picture";

    private final UserRepository userRepository = mock(UserRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final WelcomeMailService welcomeMailService = mock(WelcomeMailService.class);
    private final AdminAccessService adminAccessService = mock(AdminAccessService.class);
    private final RegistrationService service =
            new RegistrationService(userRepository, passwordEncoder, welcomeMailService, adminAccessService);

    @Test
    void registerRefusesAnEmailAlreadyUsed() {
        when(userRepository.existsByEmail(EMAIL)).thenReturn(true);

        assertThatThrownBy(() -> service.register(new RegisterRequest("Alice", EMAIL, PASSWORD)))
                .isInstanceOf(EmailAlreadyUsedException.class)
                .hasMessage("L'email alice@example.com est déjà utilisé");
        verify(userRepository, never()).save(any());
    }

    @Test
    void registerRefusesACaseVariantOfAnEmailAlreadyUsed() {
        when(userRepository.existsByEmail(EMAIL)).thenReturn(true);

        assertThatThrownBy(() -> service.register(new RegisterRequest("Mallory", " Alice@Example.COM ", PASSWORD)))
                .isInstanceOf(EmailAlreadyUsedException.class)
                .hasMessage("L'email alice@example.com est déjà utilisé");
        verify(userRepository, never()).save(any());
    }

    @Test
    void registerStoresTheEmailInLowercaseWithoutItsSpaces() {
        when(passwordEncoder.encode(PASSWORD)).thenReturn(HASH);
        when(userRepository.save(any(UserEntity.class))).thenAnswer(invocation -> withId(invocation.getArgument(0)));

        UserResponse response = service.register(new RegisterRequest("Alice", " Alice@Example.COM ", PASSWORD));

        assertThat(response.email()).isEqualTo(EMAIL);
        verify(welcomeMailService).send(EMAIL, "Alice");
    }

    @Test
    void aRegistrationThatLosesARaceOnTheEmailIsRefusedAsAnEmailAlreadyUsed() {
        when(userRepository.existsByEmail(EMAIL)).thenReturn(false, true);
        when(passwordEncoder.encode(PASSWORD)).thenReturn(HASH);
        when(userRepository.save(any(UserEntity.class))).thenThrow(new DataIntegrityViolationException("users_email"));

        assertThatThrownBy(() -> service.register(new RegisterRequest("Alice", EMAIL, PASSWORD)))
                .isInstanceOf(EmailAlreadyUsedException.class);
        verifyNoInteractions(welcomeMailService);
    }

    @Test
    void aViolationThatLeavesTheAddressFreeIsNotReportedAsAnEmailAlreadyUsed() {
        DataIntegrityViolationException tooLong = new DataIntegrityViolationException("value too long");
        when(passwordEncoder.encode(PASSWORD)).thenReturn(HASH);
        when(userRepository.save(any(UserEntity.class))).thenThrow(tooLong);

        assertThatThrownBy(() -> service.register(new RegisterRequest("Alice", EMAIL, PASSWORD))).isSameAs(tooLong);
    }

    @Test
    void registerCreatesALocalAccountWithAHashedPasswordAndWelcomesIt() {
        when(passwordEncoder.encode(PASSWORD)).thenReturn(HASH);
        when(userRepository.save(any(UserEntity.class))).thenAnswer(invocation -> withId(invocation.getArgument(0)));

        UserResponse response = service.register(new RegisterRequest("Alice", EMAIL, PASSWORD));

        ArgumentCaptor<UserEntity> saved = ArgumentCaptor.forClass(UserEntity.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().getPassword()).isEqualTo(HASH);
        assertThat(response.email()).isEqualTo(EMAIL);
        assertThat(response.provider()).isEqualTo(AuthProviderType.LOCAL);
        verify(welcomeMailService).send(EMAIL, "Alice");
    }

    @Test
    void aFailedWelcomeMailDoesNotFailTheRegistration() {
        when(passwordEncoder.encode(PASSWORD)).thenReturn(HASH);
        when(userRepository.save(any(UserEntity.class))).thenAnswer(invocation -> withId(invocation.getArgument(0)));
        doThrow(new MailSendException("down")).when(welcomeMailService).send(EMAIL, "Alice");

        UserResponse response = service.register(new RegisterRequest("Alice", EMAIL, PASSWORD));

        assertThat(response.id()).isEqualTo(1L);
    }

    @Test
    void aGoogleSignInUsesTheExistingAccountOfTheEmail() {
        UserEntity existing = new UserEntity("Alice", EMAIL, HASH, AuthProviderType.LOCAL);
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(existing));

        assertThat(service.googleAccount(EMAIL, "Alice G", PICTURE)).isSameAs(existing);
        verify(userRepository, never()).save(any());
        verifyNoInteractions(welcomeMailService);
    }

    @Test
    void aFirstGoogleSignInCreatesAPasswordlessAccountWithThePictureAsAvatar() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());
        when(userRepository.save(any(UserEntity.class))).thenAnswer(invocation -> withId(invocation.getArgument(0)));

        UserEntity created = service.googleAccount(EMAIL, "Alice G", PICTURE);

        assertThat(created.getProvider()).isEqualTo(AuthProviderType.GOOGLE);
        assertThat(created.getPassword()).isNull();
        assertThat(created.getAvatarUrl()).isEqualTo(PICTURE);
        verify(welcomeMailService).send(EMAIL, "Alice G");
    }

    @Test
    void aGoogleSignInThatLosesARaceOnItsFirstVisitSignsInTheAccountTheOtherOneCreated() {
        UserEntity winner = withId(new UserEntity("Alice G", EMAIL, null, AuthProviderType.GOOGLE));
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.empty())
                .thenReturn(Optional.of(winner));
        when(userRepository.save(any(UserEntity.class))).thenThrow(new DataIntegrityViolationException("users_email"));

        assertThat(service.googleAccount(EMAIL, "Alice G", PICTURE)).isSameAs(winner);
        verifyNoInteractions(welcomeMailService);
    }

    private static UserEntity withId(UserEntity user) {
        ReflectionTestUtils.setField(user, "id", 1L);

        return user;
    }
}
