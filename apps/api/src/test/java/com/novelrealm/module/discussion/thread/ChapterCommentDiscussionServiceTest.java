package com.novelrealm.module.discussion.thread;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import com.novelrealm.module.discussion.comment.ChapterCommentEntity;
import com.novelrealm.module.discussion.mention.MentionService;
import com.novelrealm.module.discussion.mention.MentionResponse;
import com.novelrealm.module.discussion.message.MentionPostedEvent;
import com.novelrealm.module.discussion.message.MessagePostedEvent;
import com.novelrealm.module.discussion.message.SourceKind;
import com.novelrealm.module.discussion.reaction.CommentReactionService;
import com.novelrealm.module.discussion.vote.CommentVoteService;

class ChapterCommentDiscussionServiceTest {

    private static final long AUTHOR_ID = 3L;
    private static final long MENTIONED_ID = 9L;
    private static final long CHAPTER_ID = 4L;
    private static final long MESSAGE_ID = 20L;

    private final MentionService mentions = mock(MentionService.class);
    private final CommentReactionService reactions = mock(CommentReactionService.class);
    private final CommentVoteService votes = mock(CommentVoteService.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final ChapterCommentDiscussionService service =
            new ChapterCommentDiscussionService(mentions, reactions, votes, events);

    @Test
    void tellsTheMentionedUsersOfANewThreadOfTheirMention() {
        ChapterCommentEntity root = new ChapterCommentEntity(CHAPTER_ID, AUTHOR_ID, null, "Hi @friend");
        ReflectionTestUtils.setField(root, "id", MESSAGE_ID);
        MessagePostedEvent message =
                new MessagePostedEvent(
                        SourceKind.CHAPTER_COMMENT, MESSAGE_ID, AUTHOR_ID, CHAPTER_ID, null, "Hi @friend");
        List<MentionResponse> kept = List.of(new MentionResponse(MENTIONED_ID, "friend", "friend"));
        when(mentions.attach(message, List.of(MENTIONED_ID))).thenReturn(kept);

        assertThat(service.announce(root, List.of(MENTIONED_ID))).isEqualTo(kept);
        verify(events).publishEvent(new MentionPostedEvent(MENTIONED_ID, message));
    }

    @Test
    void announcesNothingForAThreadWithoutMention() {
        ChapterCommentEntity root = new ChapterCommentEntity(CHAPTER_ID, AUTHOR_ID, null, "Hi");
        when(mentions.attach(any(), any())).thenReturn(List.of());

        assertThat(service.announce(root, null)).isEmpty();
        verifyNoInteractions(events);
    }

    @Test
    void forgetsTheMentionsReactionsAndVotesOfTheMessages() {
        List<Long> messageIds = List.of(10L, 11L);

        service.forget(messageIds);

        verify(mentions).deleteFor(SourceKind.CHAPTER_COMMENT, messageIds);
        verify(reactions).deleteFor(SourceKind.CHAPTER_COMMENT, messageIds);
        verify(votes).deleteFor(SourceKind.CHAPTER_COMMENT, messageIds);
    }
}
