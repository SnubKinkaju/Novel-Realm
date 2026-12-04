package com.novelrealm.module.discussion.comment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.discussion.message.SourceKind;
import com.novelrealm.module.discussion.reaction.CommentReactionService;
import com.novelrealm.module.discussion.vote.CommentVoteService;
import com.novelrealm.module.discussion.vote.CommentVotesResponse;

class ChapterCommentFeedbackServiceTest {

    private static final String EMAIL = "reader@example.com";
    private static final long READER_ID = 3L;

    private final ChapterCommentRepository commentRepository = mock(ChapterCommentRepository.class);
    private final UserDirectoryService userDirectory = mock(UserDirectoryService.class);
    private final CommentReactionService reactions = mock(CommentReactionService.class);
    private final CommentVoteService votes = mock(CommentVoteService.class);
    private final ChapterCommentFeedbackService service =
            new ChapterCommentFeedbackService(commentRepository, userDirectory, reactions, votes);

    @Test
    void votesOnALiveMessage() {
        when(commentRepository.findById(10L)).thenReturn(Optional.of(new ChapterCommentEntity(4L, 8L, null, "Text")));
        when(userDirectory.requireIdByEmail(EMAIL)).thenReturn(READER_ID);
        CommentVotesResponse voted = new CommentVotesResponse(10L, 1, 0, 1);
        when(votes.vote(SourceKind.CHAPTER_COMMENT, 10L, READER_ID, 1)).thenReturn(voted);

        assertThat(service.vote(EMAIL, 10L, 1)).isSameAs(voted);
    }

    @Test
    void refusesAReactionOnADeletedMessage() {
        ChapterCommentEntity deleted = new ChapterCommentEntity(4L, 8L, null, "Text");
        deleted.softDelete();
        when(commentRepository.findById(10L)).thenReturn(Optional.of(deleted));

        assertThatThrownBy(() -> service.react(EMAIL, 10L, "🔥")).isInstanceOf(ChapterCommentNotFoundException.class);
        verify(reactions, never()).toggle(any(), anyLong(), anyLong(), anyString());
    }
}
