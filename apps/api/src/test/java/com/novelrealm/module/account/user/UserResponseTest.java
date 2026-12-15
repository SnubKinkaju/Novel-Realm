package com.novelrealm.module.account.user;

import static org.assertj.core.api.Assertions.assertThat;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

class UserResponseTest {

    private static final String EMAIL = "admin@example.com";
    private static final String PREFERENCES = "{\"accent\":\"gold\"}";

    @Test
    void theOwnViewCarriesTheEmailThePreferencesTheLibraryUpdateAndTheAdministratorFlag() {
        UserEntity user = user(PREFERENCES);
        user.setAutoLibraryUpdate(true);

        UserResponse response = UserResponse.own(user, true);

        assertThat(response.id()).isEqualTo(7L);
        assertThat(response.email()).isEqualTo(EMAIL);
        assertThat(response.autoLibraryUpdate()).isTrue();
        assertThat(response.preferences()).isEqualTo(JsonMapper.shared().readTree(PREFERENCES));
        assertThat(response.admin()).isTrue();
    }

    @Test
    void thePublicViewHidesTheEmailThePreferencesTheLibraryUpdateAndTheAdministratorFlag() {
        UserResponse response = UserResponse.publicView(user(PREFERENCES));

        assertThat(response.pseudo()).isEqualTo("Alice");
        assertThat(response.avatarUrl()).isEqualTo("/uploads/avatars/a.png");
        assertThat(response.email()).isNull();
        assertThat(response.autoLibraryUpdate()).isNull();
        assertThat(response.preferences()).isNull();
        assertThat(response.admin()).isFalse();
    }

    @Test
    void corruptedPreferencesAreLeftOutOfTheOwnView() {
        assertThat(UserResponse.own(user("{not json"), false).preferences()).isNull();
        assertThat(UserResponse.own(user(null), false).preferences()).isNull();
    }

    private static UserEntity user(@Nullable String preferences) {
        UserEntity user = new UserEntity("Alice", EMAIL, "hash", AuthProviderType.LOCAL);
        ReflectionTestUtils.setField(user, "id", 7L);
        user.setAvatarUrl("/uploads/avatars/a.png");
        user.setPreferences(preferences);

        return user;
    }
}
