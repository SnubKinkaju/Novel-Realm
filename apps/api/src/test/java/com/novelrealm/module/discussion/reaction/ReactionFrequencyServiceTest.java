package com.novelrealm.module.discussion.reaction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.discussion.message.SourceKind;
import com.novelrealm.module.discussion.reaction.CommentReactionRepository.ReactionUseProjection;

@DataJpaTest
@Import({PostgresContainerConfiguration.class, ReactionFrequencyService.class})
class ReactionFrequencyServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-05T12:00:00Z");
    private static final String FIRE = "🔥";
    private static final String HEART = "❤️";
    private static final String SALUTE = "🫡";

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private ReactionFrequencyService frequency;

    @MockitoBean
    private UserDirectoryService userDirectory;

    @Test
    void ranksTheReaderOwnCommentReactionsMostUsedFirst() {
        long alice = reader("alice");
        long bob = reader("bob");
        react(alice, 1L, SALUTE);
        react(alice, 2L, SALUTE);
        react(alice, 3L, FIRE);
        react(bob, 1L, HEART);

        List<FrequentReactionResponse> ranked = frequency.frequentOf(alice, 36, Instant.now());

        assertThat(ranked).extracting(FrequentReactionResponse::emoji).containsExactly(SALUTE, FIRE);
        assertThat(ranked.getFirst().score()).isCloseTo(2.0, within(0.01));
    }

    @Test
    void aReactionCountsHalfAfterTwoWeeks() {
        List<FrequentReactionResponse> ranked = ReactionFrequencyService.rank(
                List.of(use(FIRE, NOW.minus(Duration.ofDays(14))), use(HEART, NOW)), NOW, 36);

        assertThat(ranked).containsExactly(
                new FrequentReactionResponse(HEART, 1.0), new FrequentReactionResponse(FIRE, 0.5));
    }

    @Test
    void countsAHeartWithoutItsSelectorWithTheOthersAndDropsText() {
        List<FrequentReactionResponse> ranked = ReactionFrequencyService.rank(
                List.of(use("❤", NOW), use(HEART, NOW), use("lol", NOW)), NOW, 36);

        assertThat(ranked).containsExactly(new FrequentReactionResponse(HEART, 2.0));
    }

    @Test
    void keepsAtMostTheLimit() {
        List<FrequentReactionResponse> ranked = ReactionFrequencyService.rank(
                List.of(use(FIRE, NOW), use(FIRE, NOW), use(HEART, NOW), use(SALUTE, NOW.minusSeconds(60))), NOW, 2);

        assertThat(ranked).extracting(FrequentReactionResponse::emoji).containsExactly(FIRE, HEART);
    }

    private void react(long userId, long messageId, String emoji) {
        entities.persistAndFlush(new CommentReactionEntity(SourceKind.CHAPTER_COMMENT, messageId, userId, emoji));
    }

    private long reader(String pseudo) {
        return ((Number) entities.getEntityManager()
                .createNativeQuery("""
                        INSERT INTO users (pseudo, email, provider, created_at, updated_at)
                        VALUES (:pseudo, :email, 'LOCAL', now(), now()) RETURNING id
                        """)
                .setParameter("pseudo", pseudo)
                .setParameter("email", pseudo + "@example.com")
                .getSingleResult()).longValue();
    }

    private static ReactionUseProjection use(String emoji, Instant createdAt) {
        return new ReactionUseProjection() {
            @Override
            public String getEmoji() {
                return emoji;
            }

            @Override
            public Instant getCreatedAt() {
                return createdAt;
            }
        };
    }
}
