package com.novelrealm.module.account.profile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.NullNode;

import com.novelrealm.module.account.admin.AdminAccessService;
import com.novelrealm.module.account.directory.AccountDeletedEvent;
import com.novelrealm.module.account.throttle.AttemptThrottleService;
import com.novelrealm.module.account.user.AuthProviderType;
import com.novelrealm.module.account.user.UserEntity;
import com.novelrealm.module.account.user.UserNotFoundException;
import com.novelrealm.module.account.user.UserRepository;
import com.novelrealm.module.account.user.UserResponse;
import com.novelrealm.platform.storage.FileStorageService;
import com.novelrealm.platform.web.ApiException;

class ProfileServiceTest {

    private static final String EMAIL = "alice@example.com";
    private static final String HASH = "hashed";
    private static final String OLD_AVATAR = "/uploads/avatars/old.png";
    private static final String OLD_BANNER = "/uploads/banners/old.png";

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final UserRepository userRepository = mock(UserRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final FileStorageService fileStorageService = mock(FileStorageService.class);
    private final AdminAccessService adminAccessService = mock(AdminAccessService.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final AttemptThrottleService throttle = mock(AttemptThrottleService.class);
    private final ProfileService service = new ProfileService(
            userRepository, passwordEncoder, fileStorageService, adminAccessService, events, throttle);

    private final UserEntity user = signedIn(new UserEntity("Alice", EMAIL, HASH, AuthProviderType.LOCAL));

    @Test
    void theOwnProfileTellsWhetherTheUserIsAnAdministrator() {
        when(adminAccessService.isAdmin(EMAIL)).thenReturn(true);

        UserResponse response = service.ownProfile(EMAIL);

        assertThat(response.email()).isEqualTo(EMAIL);
        assertThat(response.admin()).isTrue();
    }

    @Test
    void anUnknownEmailHasNoProfile() {
        when(userRepository.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.ownProfile("nobody@example.com"))
                .isInstanceOf(UserNotFoundException.class)
                .extracting(exception -> ((UserNotFoundException) exception).code().name())
                .isEqualTo("USER_NOT_FOUND");
    }

    @Test
    void updateStripsThePseudoAndClearsAnEmptyBio() {
        user.setBio("Old bio");

        UserResponse response = service.updateProfile(EMAIL,
                new UpdateProfileRequest("  Alicia  ", "   ", null, null, null));

        assertThat(response.pseudo()).isEqualTo("Alicia");
        assertThat(response.bio()).isNull();
    }

    @Test
    void updateLeavesTheAbsentFieldsAsTheyAre() {
        user.setBio("Bio");
        user.setPreferences("{\"accent\":\"gold\"}");

        UserResponse response = service.updateProfile(EMAIL, new UpdateProfileRequest(null, null, null, null, null));

        assertThat(response.pseudo()).isEqualTo("Alice");
        assertThat(response.bio()).isEqualTo("Bio");
        assertThat(response.preferences()).isEqualTo(json("{\"accent\":\"gold\"}"));
    }

    @Test
    void theAutomaticLibraryUpdateStartsOffTurnsOnAndOffAndStaysWhenTheRequestLeavesItOut() {
        assertThat(service.ownProfile(EMAIL).autoLibraryUpdate()).isFalse();

        UserResponse on = service.updateProfile(EMAIL, new UpdateProfileRequest(null, null, null, true, null));
        UserResponse kept = service.updateProfile(EMAIL, new UpdateProfileRequest("Alicia", null, null, null, null));

        assertThat(on.autoLibraryUpdate()).isTrue();
        assertThat(kept.autoLibraryUpdate()).isTrue();
        assertThat(service.updateProfile(EMAIL, new UpdateProfileRequest(null, null, null, false, null))
                .autoLibraryUpdate()).isFalse();
        assertThat(user.isAutoLibraryUpdate()).isFalse();
    }

    @Test
    void updateRefusesAPseudoAnotherMemberGoesByAndKeepsTheOldOne() {
        when(userRepository.existsByPseudoIgnoreCaseAndIdNot(eq("bob"), any())).thenReturn(true);

        assertThatThrownBy(() -> service.updateProfile(EMAIL,
                new UpdateProfileRequest(" bob ", null, null, null, null)))
                .isInstanceOf(ApiException.class)
                .extracting(exception -> ((ApiException) exception).code().name())
                .isEqualTo("PSEUDO_TAKEN");
        assertThat(user.getPseudo()).isEqualTo("Alice");
    }

    @Test
    void updateSavesAnEditThatKeepsTheOwnPseudoEvenWhenAnotherMemberSharesIt() {
        when(userRepository.existsByPseudoIgnoreCaseAndIdNot(eq("Alice"), any())).thenReturn(true);

        UserResponse response = service.updateProfile(EMAIL,
                new UpdateProfileRequest("Alice", "New bio", null, null, null));

        assertThat(response.pseudo()).isEqualTo("Alice");
        assertThat(response.bio()).isEqualTo("New bio");
    }

    @Test
    void updateSavesAChangeOfCaseOfTheOwnPseudoEvenWhenAnotherMemberSharesIt() {
        when(userRepository.existsByPseudoIgnoreCaseAndIdNot(eq("ALICE"), any())).thenReturn(true);

        UserResponse response = service.updateProfile(EMAIL,
                new UpdateProfileRequest("ALICE", null, null, null, null));

        assertThat(response.pseudo()).isEqualTo("ALICE");
        assertThat(user.getPseudo()).isEqualTo("ALICE");
    }

    @Test
    void updateRefusesAPseudoTooShortOnceStripped() {
        assertThatThrownBy(() -> service.updateProfile(EMAIL,
                new UpdateProfileRequest("  ab  ", null, null, null, null)))
                .isInstanceOf(InvalidProfileFieldException.class)
                .extracting(exception -> ((InvalidProfileFieldException) exception).code().name())
                .isEqualTo("PSEUDO_LENGTH");
    }

    @Test
    void updateStoresAPreferencesObjectAndClearsThemOnAJsonNull() {
        UserResponse stored = service.updateProfile(EMAIL,
                new UpdateProfileRequest(null, null, null, null, json("{\"a\":1}")));
        assertThat(stored.preferences()).isEqualTo(json("{\"a\":1}"));

        UserResponse cleared = service.updateProfile(EMAIL,
                new UpdateProfileRequest(null, null, null, null, NullNode.getInstance()));
        assertThat(cleared.preferences()).isNull();
        assertThat(user.getPreferences()).isNull();
    }

    @Test
    void updateMergesThePreferencesIntoTheStoredOnesSoTheKeysOfAnotherClientStay() {
        user.setPreferences("""
                {"accent":"gold","appTheme":"mihon","pureBlack":true,"reader":{"fontSize":18,"keepScreenOn":true}}
                """);

        UserResponse response = service.updateProfile(EMAIL, new UpdateProfileRequest(null, null, null, null,
                json("{\"accent\":\"azure\",\"reader\":{\"fontSize\":20,\"fg\":null}}")));

        assertThat(response.preferences()).isEqualTo(json("""
                {"accent":"azure","appTheme":"mihon","pureBlack":true,"reader":{"fontSize":20,"keepScreenOn":true}}
                """));
    }

    @Test
    void updateRemovesAPreferenceKeySetToNull() {
        user.setPreferences("{\"accent\":\"gold\",\"reader\":{\"fontSize\":18}}");

        UserResponse response = service.updateProfile(EMAIL, new UpdateProfileRequest(null, null, null, null,
                json("{\"reader\":null}")));

        assertThat(response.preferences()).isEqualTo(json("{\"accent\":\"gold\"}"));
    }

    @Test
    void updateRefusesPreferencesThatAreNotAnObjectOrTooLarge() {
        String tooLarge = "{\"a\":\"" + "x".repeat(ProfileService.PREFERENCES_MAX_LENGTH) + "\"}";

        assertThatThrownBy(() -> service.updateProfile(EMAIL,
                new UpdateProfileRequest(null, null, null, null, json("[1]"))))
                .isInstanceOf(InvalidProfileFieldException.class)
                .extracting(exception -> ((InvalidProfileFieldException) exception).code().name())
                .isEqualTo("PREFERENCES_NOT_AN_OBJECT");
        assertThatThrownBy(() -> service.updateProfile(EMAIL,
                new UpdateProfileRequest(null, null, null, null, json(tooLarge))))
                .isInstanceOf(InvalidProfileFieldException.class)
                .extracting(exception -> ((InvalidProfileFieldException) exception).code().name())
                .isEqualTo("PREFERENCES_TOO_LARGE");
    }

    @Test
    void changePasswordStoresTheNewHashWhenTheCurrentPasswordMatches() {
        when(passwordEncoder.matches("current", HASH)).thenReturn(true);
        when(passwordEncoder.encode("brand new password")).thenReturn("new hash");

        service.changePassword(EMAIL, new ChangePasswordRequest("current", "brand new password"));

        assertThat(user.getPassword()).isEqualTo("new hash");
        verify(throttle).passwordCheckSucceeded(1L);
    }

    @Test
    void changePasswordEndsTheSessionsOfEveryDevice() {
        Instant before = Instant.now();
        when(passwordEncoder.matches("current", HASH)).thenReturn(true);

        service.changePassword(EMAIL, new ChangePasswordRequest("current", "brand new password"));

        assertThat(user.getSessionsValidFrom()).isAfterOrEqualTo(before);
    }

    @Test
    void changePasswordRefusesAWrongCurrentPassword() {
        ChangePasswordRequest guess = new ChangePasswordRequest("wrong", "brand new password");
        Instant sessionsValidFrom = user.getSessionsValidFrom();
        when(passwordEncoder.matches("wrong", HASH)).thenReturn(false);

        assertThatThrownBy(() -> service.changePassword(EMAIL, guess))
                .isInstanceOf(WrongCurrentPasswordException.class);
        assertThat(user.getPassword()).isEqualTo(HASH);
        assertThat(user.getSessionsValidFrom()).isEqualTo(sessionsValidFrom);
        verify(throttle).requirePasswordCheckAllowed(1L);
        verify(throttle, never()).passwordCheckSucceeded(anyLong());
    }

    @Test
    void changePasswordChecksNoPasswordOnceTheThrottleRefusesTheAccount() {
        RuntimeException refused = new IllegalStateException("over the limit");
        doThrow(refused).when(throttle).requirePasswordCheckAllowed(1L);

        assertThatThrownBy(() -> service.changePassword(EMAIL, new ChangePasswordRequest("guess", "a new password")))
                .isSameAs(refused);
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void changePasswordRefusesAGoogleAccount() {
        signedIn(new UserEntity("Google", EMAIL, null, AuthProviderType.GOOGLE));

        assertThatThrownBy(() -> service.changePassword(EMAIL, new ChangePasswordRequest("any", "brand new password")))
                .isInstanceOf(PasswordChangeNotAllowedException.class);
    }

    @Test
    void replacingTheAvatarStoresTheNewFileAndDeletesTheOldOne() {
        user.setAvatarUrl(OLD_AVATAR);
        MockMultipartFile file = new MockMultipartFile("file", new byte[] {1});
        when(fileStorageService.storeImage(file, 1L, "avatars", 2)).thenReturn("/uploads/avatars/new.png");

        UserResponse response = service.replaceImage(EMAIL, ProfileImageKind.AVATAR, file);

        assertThat(response.avatarUrl()).isEqualTo("/uploads/avatars/new.png");
        assertThat(user.getAvatarUrl()).isEqualTo("/uploads/avatars/new.png");
        InOrder lockFirst = inOrder(userRepository);
        lockFirst.verify(userRepository).lockWriterByEmail(EMAIL);
        lockFirst.verify(userRepository).findByEmail(EMAIL);
        verify(fileStorageService).deleteAfterCommit(OLD_AVATAR);
    }

    @Test
    void replacingTheBannerStoresTheNewFileAndDeletesTheOldOne() {
        user.setBannerUrl(OLD_BANNER);
        MockMultipartFile file = new MockMultipartFile("file", new byte[] {1});
        when(fileStorageService.storeImage(file, 1L, "banners", 4)).thenReturn("/uploads/banners/new.png");

        UserResponse response = service.replaceImage(EMAIL, ProfileImageKind.BANNER, file);

        assertThat(response.bannerUrl()).isEqualTo("/uploads/banners/new.png");
        verify(fileStorageService).deleteAfterCommit(OLD_BANNER);
    }

    @Test
    void removingThePicturesClearsTheirUrlsAndDeletesTheirFiles() {
        user.setAvatarUrl(OLD_AVATAR);
        user.setBannerUrl(OLD_BANNER);

        assertThat(service.removeImage(EMAIL, ProfileImageKind.AVATAR).avatarUrl()).isNull();
        assertThat(service.removeImage(EMAIL, ProfileImageKind.BANNER).bannerUrl()).isNull();
        assertThat(user.getAvatarUrl()).isNull();
        assertThat(user.getBannerUrl()).isNull();
        verify(userRepository, times(2)).lockWriterByEmail(EMAIL);
        verify(fileStorageService).deleteAfterCommit(OLD_AVATAR);
        verify(fileStorageService).deleteAfterCommit(OLD_BANNER);
    }

    @Test
    void deletingTheAccountDeletesTheUserAndEveryFileOfItsOwnAfterTheCommit() {
        user.setAvatarUrl(OLD_AVATAR);
        user.setBannerUrl(OLD_BANNER);

        service.deleteAccount(EMAIL);

        verify(userRepository).delete(user);
        verify(events).publishEvent(new AccountDeletedEvent(1L));
        verify(fileStorageService).deleteAllOfOwnerAfterCommit(1L);
        verifyNoMoreInteractions(fileStorageService);
    }

    private UserEntity signedIn(UserEntity signedIn) {
        ReflectionTestUtils.setField(signedIn, "id", 1L);
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(signedIn));

        return signedIn;
    }

    private JsonNode json(String content) {
        return objectMapper.readTree(content);
    }
}
