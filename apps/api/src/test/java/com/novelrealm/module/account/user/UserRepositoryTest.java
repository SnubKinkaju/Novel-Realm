package com.novelrealm.module.account.user;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.novelrealm.PostgresContainerConfiguration;

@DataJpaTest
@Import(PostgresContainerConfiguration.class)
class UserRepositoryTest {

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private UserRepository users;

    @Test
    void theEntityMapsEveryColumnOfTheUsersTable() {
        UserEntity user = new UserEntity("Mapped", "mapped@example.com", null, AuthProviderType.GOOGLE);
        user.setBio("Bio");
        user.setAvatarUrl("https://picture");
        user.setBannerUrl("/uploads/banners/b.png");
        user.setPreferences("{\"accent\":\"gold\"}");
        entities.persistAndFlush(user);
        entities.clear();

        UserEntity loaded = users.findByEmail("mapped@example.com").orElseThrow();

        assertThat(loaded.getProvider()).isEqualTo(AuthProviderType.GOOGLE);
        assertThat(loaded.getPassword()).isNull();
        assertThat(loaded.getBio()).isEqualTo("Bio");
        assertThat(loaded.getAvatarUrl()).isEqualTo("https://picture");
        assertThat(loaded.getBannerUrl()).isEqualTo("/uploads/banners/b.png");
        assertThat(loaded.getPreferences()).contains("gold");
        assertThat(loaded.getCreatedAt()).isNotNull();
    }

    @Test
    void theMentionSuggestionsMatchAPartOfThePseudoWhateverItsCase() {
        entities.persist(new UserEntity("Zalicia", "zalicia@example.com", "hash", AuthProviderType.LOCAL));
        entities.persist(new UserEntity("ALINE", "aline@example.com", "hash", AuthProviderType.LOCAL));
        entities.persist(new UserEntity("Bob", "bob@example.com", "hash", AuthProviderType.LOCAL));
        entities.flush();

        assertThat(users.findTop8ByPseudoContainingIgnoreCaseOrderByPseudoAsc("ali"))
                .extracting(UserEntity::getPseudo)
                .containsExactly("ALINE", "Zalicia");
    }
}
