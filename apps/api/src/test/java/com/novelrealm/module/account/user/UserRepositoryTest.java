package com.novelrealm.module.account.user;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Locale;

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
    void theMentionCandidatesStartingWithTheQueryComeFirstThenAWordStartingWithItThenAnyOther() {
        long requester = user("Requester");
        user("Zalicia");
        user("MaryAlison");
        user("ALINE");
        user("jean-alix");
        user("Alice");
        user("Bob");

        assertThat(pseudos(users.findMentionCandidates("ali", List.of(), requester, 8)))
                .containsExactly("Alice", "ALINE", "jean-alix", "MaryAlison", "Zalicia");
    }

    @Test
    void theMentionCandidatesIgnoreTheAccentsOfThePseudoAndOfTheQuery() {
        long requester = user("Requester");
        user("Élodie");
        user("Elonore");
        user("Kévin");

        assertThat(pseudos(users.findMentionCandidates("elo", List.of(), requester, 8)))
                .containsExactly("Élodie", "Elonore");
        assertThat(pseudos(users.findMentionCandidates("ÉLO", List.of(), requester, 8)))
                .containsExactly("Élodie", "Elonore");
        assertThat(pseudos(users.findMentionCandidates("kevi", List.of(), requester, 8))).containsExactly("Kévin");
    }

    @Test
    void theClosestPeopleComeFirstWithinEachBandButNeverBeforeABetterMatch() {
        long requester = user("Requester");
        user("Alba");
        long alpha = user("Alpha");
        long malt = user("Malt");
        long salsa = user("Salsa");

        List<UserEntity> candidates = users.findMentionCandidates("al", List.of(salsa, malt, alpha), requester, 8);

        assertThat(pseudos(candidates)).containsExactly("Alpha", "Alba", "Salsa", "Malt");
    }

    @Test
    void anEmptyQueryOffersTheClosestPeopleAloneInTheirOrderNeverTheRequesterAndNoMoreThanTheLimit() {
        long requester = user("Requester");
        long first = user("First");
        long second = user("Second");
        long third = user("Third");
        user("Stranger");

        List<UserEntity> candidates =
                users.findMentionCandidates(" ", List.of(second, requester, first, third), requester, 2);

        assertThat(pseudos(candidates)).containsExactly("Second", "First");
    }

    @Test
    void aWildcardOfLikeInTheQueryMatchesOnlyItself() {
        long requester = user("Requester");
        user("snake_case");
        user("snakeXcase");
        user("100%");
        user("1000");

        assertThat(pseudos(users.findMentionCandidates("e_c", List.of(), requester, 8))).containsExactly("snake_case");
        assertThat(pseudos(users.findMentionCandidates("0%", List.of(), requester, 8))).containsExactly("100%");
    }

    private long user(String pseudo) {
        UserEntity user = new UserEntity(pseudo, pseudo.toLowerCase(Locale.ROOT) + "@example.com", "hash",
                AuthProviderType.LOCAL);

        return entities.persistAndFlush(user).getId();
    }

    private static List<String> pseudos(List<UserEntity> candidates) {
        return candidates.stream().map(UserEntity::getPseudo).toList();
    }
}
