package com.novelrealm.module.account.user;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class UserResponseTest {

    private static final String EMAIL = "admin@example.com";

    @Test
    void theOwnViewCarriesTheEmailAndTheAdministratorFlag() {
        UserResponse response = UserResponse.own(user(), true);

        assertThat(response.id()).isEqualTo(7L);
        assertThat(response.email()).isEqualTo(EMAIL);
        assertThat(response.admin()).isTrue();
    }

    @Test
    void thePublicViewHidesTheEmailAndTheAdministratorFlag() {
        UserResponse response = UserResponse.publicView(user());

        assertThat(response.pseudo()).isEqualTo("Alice");
        assertThat(response.avatarUrl()).isEqualTo("/uploads/avatars/a.png");
        assertThat(response.email()).isNull();
        assertThat(response.admin()).isFalse();
    }

    private static UserEntity user() {
        UserEntity user = new UserEntity("Alice", EMAIL, "hash", AuthProviderType.LOCAL);
        ReflectionTestUtils.setField(user, "id", 7L);
        user.setAvatarUrl("/uploads/avatars/a.png");

        return user;
    }
}
