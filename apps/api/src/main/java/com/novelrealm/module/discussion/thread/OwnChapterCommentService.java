package com.novelrealm.module.discussion.thread;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.HiddenMembersProjection;
import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.discussion.comment.ChapterCommentEntity;
import com.novelrealm.module.discussion.comment.ChapterCommentRepository;
import com.novelrealm.module.discussion.comment.ChapterCommentResponse;
import com.novelrealm.module.discussion.live.DiscussionChangedEvent;
import com.novelrealm.module.discussion.message.DiscussionErrorKind;
import com.novelrealm.module.discussion.message.SourceKind;
import com.novelrealm.platform.web.ApiException;

/**
 * What the author of a live message under a chapter does with it: edit its text, or delete it. Its mentions are never
 * edited: changing them afterwards would notify people of a message they never received as it reads.
 */
@Service
class OwnChapterCommentService {

    private final ChapterCommentRepository commentRepository;
    private final UserDirectoryService userDirectory;
    private final ChapterCommentResponseService responses;
    private final ChapterCommentDiscussionService discussion;
    private final ApplicationEventPublisher events;

    OwnChapterCommentService(
            ChapterCommentRepository commentRepository,
            UserDirectoryService userDirectory,
            ChapterCommentResponseService responses,
            ChapterCommentDiscussionService discussion,
            ApplicationEventPublisher events) {
        this.commentRepository = commentRepository;
        this.userDirectory = userDirectory;
        this.responses = responses;
        this.discussion = discussion;
        this.events = events;
    }

    /**
     * @throws ApiException when the message does not exist or is deleted
     * @throws ApiException when another user wrote it
     */
    @Transactional
    ChapterCommentResponse update(String email, Long commentId, String body) {
        Long authorId = userDirectory.requireIdByEmail(email);
        ChapterCommentEntity comment = findOwned(authorId, commentId);
        comment.setBody(body.strip());

        events.publishEvent(new DiscussionChangedEvent(comment.getChapterId(), SourceKind.CHAPTER_COMMENT, null));

        HiddenMembersProjection hidden = userDirectory.hiddenFrom(authorId);
        List<ChapterCommentEntity> replies = liveRepliesOf(comment, hidden);

        return responses.threads(List.of(comment), Map.of(comment.getId(), replies), authorId, hidden).getFirst();
    }

    /** Deletes the message and, for a root, its whole thread: the foreign key of the replies cascades. */
    @Transactional
    void delete(String email, Long commentId) {
        ChapterCommentEntity comment = findOwned(userDirectory.requireIdByEmail(email), commentId);
        List<Long> replyIds = comment.isRoot() ? commentRepository.findLiveReplyIdsOf(comment.getId()) : List.of();
        List<Long> deletedIds = Stream.concat(Stream.of(comment.getId()), replyIds.stream()).toList();

        discussion.forget(deletedIds);
        commentRepository.delete(comment);

        events.publishEvent(new DiscussionChangedEvent(comment.getChapterId(), SourceKind.CHAPTER_COMMENT, null));
    }

    private ChapterCommentEntity findOwned(Long authorId, Long commentId) {
        userDirectory.lockWriter(authorId);
        ChapterCommentEntity comment = commentRepository.findById(commentId)
                .filter(candidate -> !candidate.isDeleted())
                .orElseThrow(() -> new ApiException(DiscussionErrorKind.COMMENT_NOT_FOUND));
        if (!comment.getUserId().equals(authorId)) {
            throw new ApiException(DiscussionErrorKind.COMMENT_NOT_OWNED);
        }

        return comment;
    }

    private List<ChapterCommentEntity> liveRepliesOf(ChapterCommentEntity comment, HiddenMembersProjection hidden) {
        return comment.isRoot()
                ? commentRepository.findVisibleRepliesOf(List.of(comment.getId()), hidden.asParameter())
                : List.of();
    }
}
