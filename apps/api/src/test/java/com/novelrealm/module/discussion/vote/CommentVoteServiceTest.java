package com.novelrealm.module.discussion.vote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.discussion.message.InvalidCommentException;
import com.novelrealm.module.discussion.message.SourceKind;

@DataJpaTest
@Import({PostgresContainerConfiguration.class, CommentVoteService.class})
class CommentVoteServiceTest {

    private static final long MESSAGE_ID = 7L;
    private static final int FOR = 1;
    private static final int AGAINST = -1;

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private CommentVoteService votes;

    @Test
    void aFirstVoteCountsAndIsTheReaderOwn() {
        long alice = reader("alice");

        CommentVotesResponse response = votes.vote(SourceKind.CHAPTER_COMMENT, MESSAGE_ID, alice, FOR);

        assertThat(response).isEqualTo(new CommentVotesResponse(MESSAGE_ID, 1, 0, FOR));
    }

    @Test
    void votingTheSameWayAgainRemovesTheVote() {
        long alice = reader("alice");
        votes.vote(SourceKind.CHAPTER_COMMENT, MESSAGE_ID, alice, AGAINST);

        CommentVotesResponse response = votes.vote(SourceKind.CHAPTER_COMMENT, MESSAGE_ID, alice, AGAINST);

        assertThat(response).isEqualTo(new CommentVotesResponse(MESSAGE_ID, 0, 0, 0));
    }

    @Test
    void votingTheOtherWaySwitchesTheVote() {
        long alice = reader("alice");
        long bob = reader("bob");
        votes.vote(SourceKind.PASSAGE_COMMENT, MESSAGE_ID, bob, FOR);
        votes.vote(SourceKind.PASSAGE_COMMENT, MESSAGE_ID, alice, FOR);

        CommentVotesResponse response = votes.vote(SourceKind.PASSAGE_COMMENT, MESSAGE_ID, alice, AGAINST);

        assertThat(response).isEqualTo(new CommentVotesResponse(MESSAGE_ID, 1, 1, AGAINST));
    }

    @Test
    void anAnonymousReaderHasNoVote() {
        long alice = reader("alice");
        votes.vote(SourceKind.CHAPTER_COMMENT, MESSAGE_ID, alice, FOR);

        assertThat(votes.summarize(SourceKind.CHAPTER_COMMENT, List.of(MESSAGE_ID), null))
                .containsEntry(MESSAGE_ID, new CommentVotesResponse(MESSAGE_ID, 1, 0, 0));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 2, -2})
    void refusesAValueOtherThanForOrAgainst(int value) {
        long alice = reader("alice");

        assertThatThrownBy(() -> votes.vote(SourceKind.CHAPTER_COMMENT, MESSAGE_ID, alice, value))
                .isInstanceOf(InvalidCommentException.class)
                .hasMessage("Un vote vaut +1 ou -1");
    }

    @Test
    void deletesTheVotesOfDeletedMessages() {
        long alice = reader("alice");
        votes.vote(SourceKind.CHAPTER_COMMENT, MESSAGE_ID, alice, FOR);

        votes.deleteFor(SourceKind.CHAPTER_COMMENT, List.of(MESSAGE_ID));

        assertThat(votes.summarize(SourceKind.CHAPTER_COMMENT, List.of(MESSAGE_ID), alice)).isEmpty();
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
}
