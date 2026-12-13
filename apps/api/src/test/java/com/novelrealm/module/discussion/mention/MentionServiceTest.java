package com.novelrealm.module.discussion.mention;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.account.directory.UserCardProjection;
import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.discussion.message.DiscussionErrorKind;
import com.novelrealm.module.discussion.message.MessagePostedEvent;
import com.novelrealm.module.discussion.message.SourceKind;
import com.novelrealm.platform.web.ApiException;

@DataJpaTest
@Import({PostgresContainerConfiguration.class, MentionService.class})
class MentionServiceTest {

    private static final long MESSAGE_ID = 42L;
    private static final long UNKNOWN_USER_ID = 999_999L;

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private MentionService mentions;

    @MockitoBean
    private UserDirectoryService userDirectory;

    private final Map<Long, UserCardProjection> directory = new HashMap<>();

    @BeforeEach
    void answerFromTheDirectory() {
        when(userDirectory.mentionCards(anyCollection(), anyLong(), anyBoolean())).thenAnswer(invocation -> {
            Collection<?> ids = invocation.getArgument(0);

            return directory.entrySet().stream()
                    .filter(entry -> ids.contains(entry.getKey()))
                    .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        });
    }

    @Test
    void keepsOnlyTheExistingOthersWhosePseudoIsWritten() {
        long author = reader("author");
        long alice = reader("alice");
        long bob = reader("bob");

        List<MentionResponse> kept = mentions.attach(
                message(author, "hello @alice and @author"),
                List.of(alice, bob, author, UNKNOWN_USER_ID, alice));

        assertThat(kept).containsExactly(new MentionResponse(alice, "alice", "alice"));
        assertThat(mentions.mentionsOf(SourceKind.CHAPTER_COMMENT, List.of(MESSAGE_ID), author))
                .containsEntry(MESSAGE_ID, List.of(new MentionResponse(alice, "alice", "alice")));
    }

    @Test
    void readsTheMentionWithTheCurrentPseudoAndTheTypedHandle() {
        long author = reader("author");
        long alice = reader("alice");
        mentions.attach(message(author, "hi @alice"), List.of(alice));

        directory.put(alice, new UserCardProjection(alice, "alicia", "https://avatars/alicia.png"));

        assertThat(mentions.mentionsOf(SourceKind.CHAPTER_COMMENT, List.of(MESSAGE_ID), author))
                .containsEntry(MESSAGE_ID, List.of(new MentionResponse(alice, "alice", "alicia")));
        assertThat(mentions.mentionsOf(SourceKind.PASSAGE_COMMENT, List.of(MESSAGE_ID), author)).isEmpty();
    }

    @Test
    void refusesMoreMentionsThanTheCap() {
        long author = reader("author");
        List<Long> crowd = List.of(1L, 2L, 3L, 4L, 5L, 6L);

        assertThatThrownBy(() -> mentions.attach(message(author, "@everyone"), crowd))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.code()).isEqualTo(DiscussionErrorKind.TOO_MANY_MENTIONS);
                    assertThat(error.args()).isEqualTo(Map.of("max", MentionService.MAX_MENTIONS));
                });
    }

    @Test
    void noMentionedIdMeansNoMention() {
        long author = reader("author");

        assertThat(mentions.attach(message(author, "@alice"), null)).isEmpty();
        assertThat(mentions.attach(message(author, "@alice"), List.of())).isEmpty();
    }

    @Test
    void deletesTheMentionsOfDeletedMessages() {
        long author = reader("author");
        long alice = reader("alice");
        mentions.attach(message(author, "hi @alice"), List.of(alice));

        mentions.deleteFor(SourceKind.CHAPTER_COMMENT, List.of(MESSAGE_ID));

        assertThat(mentions.mentionsOf(SourceKind.CHAPTER_COMMENT, List.of(MESSAGE_ID), author)).isEmpty();
    }

    private static MessagePostedEvent message(long authorId, String body) {
        return new MessagePostedEvent(SourceKind.CHAPTER_COMMENT, MESSAGE_ID, authorId, 1L, null, body);
    }

    private long reader(String pseudo) {
        long id = ((Number) entities.getEntityManager()
                .createNativeQuery("""
                        INSERT INTO users (pseudo, email, provider, created_at, updated_at)
                        VALUES (:pseudo, :email, 'LOCAL', now(), now()) RETURNING id
                        """)
                .setParameter("pseudo", pseudo)
                .setParameter("email", pseudo + "@example.com")
                .getSingleResult()).longValue();
        directory.put(id, new UserCardProjection(id, pseudo, "https://avatars/" + pseudo + ".png"));

        return id;
    }
}
