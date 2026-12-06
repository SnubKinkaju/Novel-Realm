package com.novelrealm.module.passage.comment;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserCardProjection;
import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.discussion.live.DiscussionChangedEvent;
import com.novelrealm.module.discussion.mention.MentionResponse;
import com.novelrealm.module.discussion.message.CommentRateLimitedException;
import com.novelrealm.module.discussion.message.GifUrlValidator.GifAttachment;
import com.novelrealm.module.discussion.message.SourceKind;
import com.novelrealm.module.passage.annotation.InvalidPassageException;
import com.novelrealm.module.passage.annotation.PassageAnchorService;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;
import com.novelrealm.module.passage.annotation.PassageAnnotationKind;
import com.novelrealm.module.passage.annotation.PassageAnnotationNotFoundException;
import com.novelrealm.module.passage.annotation.PassageAnnotationRepository;

/**
 * Posting and deleting the comments hooked to a passage. A thread is one level deep, and a deleted comment takes its
 * replies, its mentions, reactions and votes along.
 */
@Service
class PassageCommentService {

    /** Shorter than under a chapter: a reader reacts to two lines in a row, the limit only stops a burst. */
    private static final Duration MIN_INTERVAL = Duration.ofSeconds(8);

    private final PassageAnnotationRepository annotationRepository;
    private final PassageAnchorService anchorService;
    private final UserDirectoryService userDirectory;
    private final PassageCommentDiscussionService discussion;
    private final ApplicationEventPublisher events;

    PassageCommentService(
            PassageAnnotationRepository annotationRepository,
            PassageAnchorService anchorService,
            UserDirectoryService userDirectory,
            PassageCommentDiscussionService discussion,
            ApplicationEventPublisher events) {
        this.annotationRepository = annotationRepository;
        this.anchorService = anchorService;
        this.userDirectory = userDirectory;
        this.discussion = discussion;
        this.events = events;
    }

    @Transactional
    PassageCommentResponse comment(String email, Long chapterId, CreatePassageCommentRequest request) {
        UserCardProjection author = userDirectory.requireCardByEmail(email);
        Anchor displayed = anchorService.anchorsOf(chapterId).requireAnchor(request.blockIndex());
        Optional<PassageAnnotationEntity> repliedTo = findReplyTarget(chapterId, request.parentId(), author.id());
        Optional<PassageAnnotationEntity> thread = repliedTo.map(PassageCommentService::threadRootOf);
        PassageAnnotationEntity saved = annotationRepository.save(compose(author.id(), thread, displayed, request));

        List<MentionResponse> mentions = discussion.announce(
                saved, repliedTo.orElse(null), displayed.blockIndex(), request.mentionedUserIds());

        events.publishEvent(new DiscussionChangedEvent(chapterId, SourceKind.PASSAGE_COMMENT, displayed.blockIndex()));

        return PassageCommentResponseService.posted(saved, author, mentions);
    }

    /** Deletes a comment or a block reaction of the reader; a comment is never edited, being short. */
    @Transactional
    void delete(String email, Long annotationId) {
        Long userId = userDirectory.requireIdByEmail(email);
        PassageAnnotationEntity annotation = annotationRepository.findByIdAndUserId(annotationId, userId)
                .filter(found -> isDeletedByItsAuthor(found.getKind()))
                .orElseThrow(() -> new PassageAnnotationNotFoundException(annotationId));

        if (annotation.getKind() == PassageAnnotationKind.COMMENT) {
            discussion.forget(withReplies(annotation));

            events.publishEvent(new DiscussionChangedEvent(
                    annotation.getChapterId(), SourceKind.PASSAGE_COMMENT,
                    anchorService.displayedIndexOf(annotation).orElse(null)));
        }

        annotationRepository.delete(annotation);
    }

    /**
     * The comment a reply answers, as the client names it: a comment of the same chapter, in a thread whose root and
     * answered comment were not written by a member with a block between them and the author.
     */
    private Optional<PassageAnnotationEntity> findReplyTarget(Long chapterId, Long parentId, Long authorId) {
        if (parentId == null) {
            return Optional.empty();
        }

        PassageAnnotationEntity parent = annotationRepository.findByIdAndKind(parentId, PassageAnnotationKind.COMMENT)
                .filter(candidate -> candidate.getChapterId().equals(chapterId))
                .filter(candidate -> !userDirectory.blocked(authorId, candidate.getUserId()))
                .filter(candidate -> candidate.isRoot()
                        || !userDirectory.blocked(authorId, candidate.getParent().getUserId()))
                .orElseThrow(() -> new PassageAnnotationNotFoundException(parentId));
        return Optional.of(parent);
    }

    /**
     * The root of the thread a reply joins. A reply to a reply joins the same root rather than failing: for the reader
     * the gesture is the same, and the thread stays one level deep whatever the client sends.
     */
    private static PassageAnnotationEntity threadRootOf(PassageAnnotationEntity repliedTo) {
        return repliedTo.isRoot() ? repliedTo : repliedTo.getParent();
    }

    private PassageAnnotationEntity compose(
            Long authorId, Optional<PassageAnnotationEntity> thread, Anchor displayed,
            CreatePassageCommentRequest request) {
        String body = Objects.requireNonNullElse(request.body(), "").strip();
        Optional<GifAttachment> gif = GifAttachment.attached(request.gifUrl(), request.gifPreviewUrl())
                .map(attached -> attached.describedAs(request.gifId(), request.gifWidth(), request.gifHeight()));
        requireReadable(body, gif.isPresent());
        requireNotFlooding(authorId);

        // A reply takes the anchor of its thread: it belongs to the same passage and comes back in the same query.
        Anchor anchor = thread.map(PassageAnnotationEntity::anchor).orElse(displayed);
        PassageAnnotationEntity comment = PassageAnnotationEntity.comment(authorId, anchor, thread.orElse(null), body);

        if (request.isSpoiler()) {
            comment.hideAsSpoiler();
        }

        gif.ifPresent(comment::attachGif);

        return comment;
    }

    private static void requireReadable(String body, boolean withGif) {
        if (body.isEmpty() && !withGif) {
            throw new InvalidPassageException("Le message ne peut pas être vide");
        }

        if (body.length() > PassageAnnotationEntity.MAX_BODY_LENGTH) {
            throw new InvalidPassageException(
                    "Le message ne peut pas dépasser " + PassageAnnotationEntity.MAX_BODY_LENGTH + " caractères");
        }
    }

    private void requireNotFlooding(Long authorId) {
        Instant since = Instant.now().minus(MIN_INTERVAL);

        if (annotationRepository.existsByUserIdAndKindAndCreatedAtAfter(
                authorId, PassageAnnotationKind.COMMENT, since)) {
            throw new CommentRateLimitedException(MIN_INTERVAL.toSeconds());
        }
    }

    /** The comment and, for a root, its replies, which the database deletes with it. */
    private List<Long> withReplies(PassageAnnotationEntity comment) {
        List<Long> ids = new ArrayList<>();
        ids.add(comment.getId());

        if (comment.isRoot()) {
            ids.addAll(annotationRepository.findReplyIds(comment.getId()));
        }

        return ids;
    }

    private static boolean isDeletedByItsAuthor(PassageAnnotationKind kind) {
        return switch (kind) {
            case COMMENT, REACTION -> true;
            case HIGHLIGHT, QUOTE -> false;
        };
    }
}
