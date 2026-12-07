package com.novelrealm.module.discussion.mention;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.stream.LongStream;

import org.junit.jupiter.api.Test;

import com.novelrealm.module.account.directory.UserCardProjection;
import com.novelrealm.module.account.directory.UserDirectoryService;

class MentionSuggestionServiceTest {

    private static final long REQUESTER_ID = 1L;

    private final UserDirectoryService userDirectory = mock(UserDirectoryService.class);
    private final MentionSuggestionService service = new MentionSuggestionService(userDirectory);

    @Test
    void ranksTheParticipantsByTheirClosestRoleAndNamesItBesideEachSuggestion() {
        List<ParticipantProjection> participants = List.of(
                new ParticipantProjection(5L, ConversationRole.CHAPTER_COMMENTER),
                new ParticipantProjection(7L, ConversationRole.CHAPTER_COMMENTER),
                new ParticipantProjection(7L, ConversationRole.REPLIED_AUTHOR),
                new ParticipantProjection(5L, ConversationRole.THREAD_PARTICIPANT),
                new ParticipantProjection(REQUESTER_ID, ConversationRole.REPLIED_AUTHOR));
        when(userDirectory.mentionCandidates("al", List.of(7L, 5L), REQUESTER_ID, 8))
                .thenReturn(List.of(card(5L, "Alba"), card(9L, "Alpha")));

        List<MentionSuggestionResponse> suggestions = service.suggest(REQUESTER_ID, "al", participants);

        assertThat(suggestions).containsExactly(
                new MentionSuggestionResponse(
                        5L, "Alba", "https://avatars/Alba.png", ConversationRole.THREAD_PARTICIPANT),
                new MentionSuggestionResponse(9L, "Alpha", "https://avatars/Alpha.png", null));
    }

    @Test
    void anAbsentQueryAsksForTheParticipantsAlone() {
        List<ParticipantProjection> participants =
                List.of(new ParticipantProjection(4L, ConversationRole.PASSAGE_COMMENTER));
        when(userDirectory.mentionCandidates("", List.of(4L), REQUESTER_ID, 8)).thenReturn(List.of(card(4L, "Bob")));

        assertThat(service.suggest(REQUESTER_ID, null, participants))
                .containsExactly(new MentionSuggestionResponse(
                        4L, "Bob", "https://avatars/Bob.png", ConversationRole.PASSAGE_COMMENTER));
    }

    @Test
    void onlyTheClosestParticipantsWeighOnTheOrder() {
        List<ParticipantProjection> participants = LongStream.rangeClosed(2, 80)
                .mapToObj(userId -> new ParticipantProjection(userId, ConversationRole.CHAPTER_COMMENTER))
                .toList();

        service.suggest(REQUESTER_ID, "", participants);

        verify(userDirectory).mentionCandidates(
                eq(""), eq(LongStream.rangeClosed(2, 51).boxed().toList()), eq(REQUESTER_ID), eq(8));
    }

    private static UserCardProjection card(long id, String pseudo) {
        return new UserCardProjection(id, pseudo, "https://avatars/" + pseudo + ".png");
    }
}
