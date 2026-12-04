package com.novelrealm.module.passage.comment;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.discussion.message.SourceKind;
import com.novelrealm.module.discussion.reaction.CommentReactionService;
import com.novelrealm.module.discussion.reaction.CommentReactionsResponse;
import com.novelrealm.module.discussion.vote.CommentVoteService;
import com.novelrealm.module.discussion.vote.CommentVotesResponse;
import com.novelrealm.module.passage.annotation.PassageAnnotationKind;
import com.novelrealm.module.passage.annotation.PassageAnnotationNotFoundException;
import com.novelrealm.module.passage.annotation.PassageAnnotationRepository;

/**
 * The reactions and votes of the readers on a comment of a passage, not on the block it hangs on. Only a comment takes
 * them: a reaction, a quote or a highlight answers as missing.
 */
@Service
class PassageCommentFeedbackService {

    private final PassageAnnotationRepository annotationRepository;
    private final UserDirectoryService userDirectory;
    private final CommentReactionService reactions;
    private final CommentVoteService votes;

    PassageCommentFeedbackService(
            PassageAnnotationRepository annotationRepository,
            UserDirectoryService userDirectory,
            CommentReactionService reactions,
            CommentVoteService votes) {
        this.annotationRepository = annotationRepository;
        this.userDirectory = userDirectory;
        this.reactions = reactions;
        this.votes = votes;
    }

    @Transactional
    CommentReactionsResponse react(String email, Long annotationId, String emoji) {
        requireComment(annotationId);

        return reactions.toggle(
                SourceKind.PASSAGE_COMMENT, annotationId, userDirectory.requireIdByEmail(email), emoji);
    }

    @Transactional
    CommentVotesResponse vote(String email, Long annotationId, int value) {
        requireComment(annotationId);

        return votes.vote(SourceKind.PASSAGE_COMMENT, annotationId, userDirectory.requireIdByEmail(email), value);
    }

    private void requireComment(Long annotationId) {
        annotationRepository.findByIdAndKind(annotationId, PassageAnnotationKind.COMMENT)
                .orElseThrow(() -> new PassageAnnotationNotFoundException(annotationId));
    }
}
