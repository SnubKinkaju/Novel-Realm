package com.novelrealm.module.passage.comment;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import com.novelrealm.module.account.directory.HiddenMembersProjection;
import com.novelrealm.module.account.directory.UserCardProjection;
import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.discussion.mention.MentionResponse;
import com.novelrealm.module.discussion.mention.MentionService;
import com.novelrealm.module.discussion.message.SourceKind;
import com.novelrealm.module.discussion.reaction.CommentReactionService;
import com.novelrealm.module.discussion.reaction.CommentReactionsResponse;
import com.novelrealm.module.discussion.vote.CommentVoteService;
import com.novelrealm.module.discussion.vote.CommentVotesResponse;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity;

/**
 * Turns passage comments into their responses, with their authors, mentions, reactions and votes loaded in one batch
 * per kind for the whole thread, never one query per message.
 */
@Service
class PassageCommentResponseService {

    private final UserDirectoryService userDirectory;
    private final MentionService mentions;
    private final CommentReactionService reactions;
    private final CommentVoteService votes;

    PassageCommentResponseService(
            UserDirectoryService userDirectory,
            MentionService mentions,
            CommentReactionService reactions,
            CommentVoteService votes) {
        this.userDirectory = userDirectory;
        this.mentions = mentions;
        this.reactions = reactions;
        this.votes = votes;
    }

    /**
     * The root comments among these, each with its replies, oldest first.
     *
     * @param hidden the members whose reactions and votes the reader does not see
     */
    List<PassageCommentResponse> threads(
            List<PassageAnnotationEntity> comments, @Nullable Long readerId, HiddenMembersProjection hidden) {
        List<Long> ids = comments.stream().map(PassageAnnotationEntity::getId).toList();
        List<Long> authorIds = comments.stream().map(PassageAnnotationEntity::getUserId).distinct().toList();
        Feedback feedback = new Feedback(
                readerId,
                userDirectory.cardsByIds(authorIds),
                mentions.mentionsOf(SourceKind.PASSAGE_COMMENT, ids, readerId),
                reactions.summarize(SourceKind.PASSAGE_COMMENT, ids, readerId, hidden),
                votes.summarize(SourceKind.PASSAGE_COMMENT, ids, readerId, hidden));

        Map<Long, List<PassageAnnotationEntity>> repliesByRoot = comments.stream()
                .filter(comment -> !comment.isRoot())
                .collect(Collectors.groupingBy(reply -> reply.getThreadRoot().getId()));
        return comments.stream()
                .filter(PassageAnnotationEntity::isRoot)
                .filter(root -> !root.isDeleted() || repliesByRoot.containsKey(root.getId()))
                .map(root -> toResponse(root, repliesByRoot.getOrDefault(root.getId(), List.of()), feedback))
                .toList();
    }

    /** A comment just posted by {@code author}, which carries no reaction nor vote yet. */
    static PassageCommentResponse posted(
            PassageAnnotationEntity comment, UserCardProjection author, List<MentionResponse> kept) {
        Feedback feedback = new Feedback(
                author.id(), Map.of(author.id(), author), Map.of(comment.getId(), kept), Map.of(), Map.of());
        return toResponse(comment, List.of(), feedback);
    }

    private static PassageCommentResponse toResponse(
            PassageAnnotationEntity comment, List<PassageAnnotationEntity> replies, Feedback feedback) {
        Long id = comment.getId();
        Long authorId = comment.getUserId();
        UserCardProjection author = feedback.authors().get(authorId);
        CommentReactionsResponse commentReactions =
                feedback.reactions().getOrDefault(id, CommentReactionsResponse.none(id));
        CommentVotesResponse commentVotes = feedback.votes().getOrDefault(id, CommentVotesResponse.none(id));
        List<PassageCommentResponse> replyResponses = replies.stream()
                .sorted(Comparator.comparing(PassageAnnotationEntity::getCreatedAt))
                .map(reply -> toResponse(reply, List.of(), feedback))
                .toList();

        if (comment.isDeleted()) {
            return new PassageCommentResponse(
                    id, 0L, null, null, "", comment.isSpoiler(), false, comment.getCreatedAt(), List.of(),
                    null, null, null, null, null, List.of(), List.of(), 0L, 0L, 0, replyResponses, false, true);
        }

        return new PassageCommentResponse(
                id,
                authorId,
                author == null ? null : author.pseudo(),
                author == null ? null : author.avatarUrl(),
                comment.getBody(),
                comment.isSpoiler(),
                authorId.equals(feedback.readerId()),
                comment.getCreatedAt(),
                feedback.mentions().getOrDefault(id, List.of()),
                comment.getGifUrl(),
                comment.getGifPreviewUrl(),
                comment.getGifFavoriteKey(),
                comment.getGifWidth(),
                comment.getGifHeight(),
                commentReactions.reactions(),
                commentReactions.myReactions(),
                commentVotes.likes(),
                commentVotes.dislikes(),
                commentVotes.myVote(),
                replyResponses,
                author == null || author.deleted(), false);
    }

    /** @param authors the cards of the authors, without those deleted between the two reads, who show blank */
    private record Feedback(
            @Nullable Long readerId,
            Map<Long, UserCardProjection> authors,
            Map<Long, List<MentionResponse>> mentions,
            Map<Long, CommentReactionsResponse> reactions,
            Map<Long, CommentVotesResponse> votes) {
    }
}
