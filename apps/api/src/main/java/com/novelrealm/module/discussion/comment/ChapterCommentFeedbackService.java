package com.novelrealm.module.discussion.comment;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.discussion.message.SourceKind;
import com.novelrealm.module.discussion.reaction.CommentReactionService;
import com.novelrealm.module.discussion.reaction.CommentReactionsResponse;
import com.novelrealm.module.discussion.vote.CommentVoteService;
import com.novelrealm.module.discussion.vote.CommentVotesResponse;

/** The reactions and votes of the readers on a live message under a chapter, the author's own included. */
@Service
class ChapterCommentFeedbackService {

    private final ChapterCommentRepository commentRepository;
    private final UserDirectoryService userDirectory;
    private final CommentReactionService reactions;
    private final CommentVoteService votes;

    ChapterCommentFeedbackService(
            ChapterCommentRepository commentRepository,
            UserDirectoryService userDirectory,
            CommentReactionService reactions,
            CommentVoteService votes) {
        this.commentRepository = commentRepository;
        this.userDirectory = userDirectory;
        this.reactions = reactions;
        this.votes = votes;
    }

    /** @throws ChapterCommentNotFoundException when the message does not exist or is deleted */
    @Transactional
    CommentReactionsResponse react(String email, Long commentId, String emoji) {
        requireLiveComment(commentId);

        return reactions.toggle(SourceKind.CHAPTER_COMMENT, commentId, userDirectory.requireIdByEmail(email), emoji);
    }

    /** @throws ChapterCommentNotFoundException when the message does not exist or is deleted */
    @Transactional
    CommentVotesResponse vote(String email, Long commentId, int value) {
        requireLiveComment(commentId);

        return votes.vote(SourceKind.CHAPTER_COMMENT, commentId, userDirectory.requireIdByEmail(email), value);
    }

    private void requireLiveComment(Long commentId) {
        commentRepository.findById(commentId)
                .filter(comment -> !comment.isDeleted())
                .orElseThrow(() -> new ChapterCommentNotFoundException(commentId));
    }
}
