package com.novelrealm.module.passage.comment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.discussion.message.SourceKind;
import com.novelrealm.module.discussion.reaction.CommentReactionService;
import com.novelrealm.module.discussion.reaction.CommentReactionsResponse;
import com.novelrealm.module.discussion.vote.CommentVoteService;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;
import com.novelrealm.module.passage.annotation.PassageAnnotationKind;
import com.novelrealm.module.passage.annotation.PassageAnnotationNotFoundException;
import com.novelrealm.module.passage.annotation.PassageAnnotationRepository;

class PassageCommentFeedbackServiceTest {

    private static final String EMAIL = "reader@example.com";
    private static final long READER_ID = 3L;
    private static final long COMMENT_ID = 10L;

    private final PassageAnnotationRepository annotationRepository = mock(PassageAnnotationRepository.class);
    private final UserDirectoryService userDirectory = mock(UserDirectoryService.class);
    private final CommentReactionService reactions = mock(CommentReactionService.class);
    private final CommentVoteService votes = mock(CommentVoteService.class);
    private final PassageCommentFeedbackService service =
            new PassageCommentFeedbackService(annotationRepository, userDirectory, reactions, votes);

    @Test
    void togglesTheEmojiOfTheReaderOnAPassageComment() {
        PassageAnnotationEntity comment = PassageAnnotationEntity.comment(8L, new Anchor(4L, 0, "hash"), null, "Text");
        when(annotationRepository.findByIdAndKind(COMMENT_ID, PassageAnnotationKind.COMMENT))
                .thenReturn(Optional.of(comment));
        when(userDirectory.requireIdByEmail(EMAIL)).thenReturn(READER_ID);
        CommentReactionsResponse toggled = new CommentReactionsResponse(COMMENT_ID, List.of(), List.of());
        when(reactions.toggle(SourceKind.PASSAGE_COMMENT, COMMENT_ID, READER_ID, "🔥")).thenReturn(toggled);

        assertThat(service.react(EMAIL, COMMENT_ID, "🔥")).isSameAs(toggled);
    }

    @Test
    void refusesAVoteOnAnAnnotationThatIsNotAComment() {
        when(annotationRepository.findByIdAndKind(COMMENT_ID, PassageAnnotationKind.COMMENT))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.vote(EMAIL, COMMENT_ID, 1))
                .isInstanceOf(PassageAnnotationNotFoundException.class)
                .hasMessage("Annotation introuvable : 10");
        verify(votes, never()).vote(any(), anyLong(), anyLong(), anyInt());
    }
}
