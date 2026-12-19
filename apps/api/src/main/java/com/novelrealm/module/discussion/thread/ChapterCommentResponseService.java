package com.novelrealm.module.discussion.thread;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import com.novelrealm.module.account.directory.HiddenMembersProjection;
import com.novelrealm.module.account.directory.UserCardProjection;
import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.discussion.comment.ChapterCommentEntity;
import com.novelrealm.module.discussion.comment.ChapterCommentResponse;
import com.novelrealm.module.discussion.mention.MentionService;
import com.novelrealm.module.discussion.mention.MentionResponse;
import com.novelrealm.module.discussion.message.SourceKind;
import com.novelrealm.module.discussion.reaction.CommentReactionService;
import com.novelrealm.module.discussion.reaction.CommentReactionsResponse;
import com.novelrealm.module.discussion.vote.CommentVoteService;
import com.novelrealm.module.discussion.vote.CommentVotesResponse;

/**
 * Turns the messages under a chapter into their responses, with their authors, mentions, reactions and votes loaded in
 * one batch per kind for a whole page of threads, never one query per message.
 */
@Service
class ChapterCommentResponseService {

    /** The two timestamps are set apart by the clock, not to the nanosecond: an edit is later than this. */
    private static final long EDIT_TOLERANCE_SECONDS = 1;

    private final UserDirectoryService userDirectory;
    private final MentionService mentions;
    private final CommentReactionService reactions;
    private final CommentVoteService votes;

    ChapterCommentResponseService(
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
     * The threads opened by these roots, each with its replies of {@code repliesByRoot}.
     *
     * @param readerId the reader whose messages, reactions and votes are marked, or null for an anonymous reader
     * @param hidden the members whose reactions and votes the reader does not see
     */
    List<ChapterCommentResponse> threads(List<ChapterCommentEntity> roots,
            Map<Long, List<ChapterCommentEntity>> repliesByRoot, @Nullable Long readerId,
            HiddenMembersProjection hidden) {
        List<ChapterCommentEntity> messages = Stream.concat(
                roots.stream(), repliesByRoot.values().stream().flatMap(List::stream)).toList();
        Feedback feedback = load(messages, readerId, hidden);

        return roots.stream()
                .filter(root -> !root.isDeleted() || repliesByRoot.containsKey(root.getId()))
                .map(root -> toResponse(root, repliesByRoot.getOrDefault(root.getId(), List.of()), feedback))
                .toList();
    }

    /** A message just posted by {@code author}, which carries no reply, reaction nor vote yet. */
    static ChapterCommentResponse posted(
            ChapterCommentEntity comment, UserCardProjection author, List<MentionResponse> kept) {
        Feedback feedback = new Feedback(
                author.id(), Map.of(author.id(), author), Map.of(comment.getId(), kept), Map.of(), Map.of());
        return toResponse(comment, List.of(), feedback);
    }

    private Feedback load(
            List<ChapterCommentEntity> messages, @Nullable Long readerId, HiddenMembersProjection hidden) {
        List<Long> ids = messages.stream().map(ChapterCommentEntity::getId).toList();
        List<Long> authorIds = messages.stream().map(ChapterCommentEntity::getUserId).distinct().toList();

        return new Feedback(
                readerId,
                userDirectory.cardsByIds(authorIds),
                mentions.mentionsOf(SourceKind.CHAPTER_COMMENT, ids, readerId),
                reactions.summarize(SourceKind.CHAPTER_COMMENT, ids, readerId, hidden),
                votes.summarize(SourceKind.CHAPTER_COMMENT, ids, readerId, hidden));
    }

    private static ChapterCommentResponse toResponse(
            ChapterCommentEntity comment, List<ChapterCommentEntity> replies, Feedback feedback) {
        List<ChapterCommentResponse> replyResponses = replies.stream()
                .map(reply -> toResponse(reply, List.of(), feedback))
                .toList();
        return comment.isDeleted()
                ? tombstone(comment, replyResponses)
                : liveResponse(comment, replyResponses, feedback);
    }

    private static ChapterCommentResponse liveResponse(
            ChapterCommentEntity comment, List<ChapterCommentResponse> replies, Feedback feedback) {
        Long id = comment.getId();
        Long authorId = comment.getUserId();
        UserCardProjection author = feedback.authors().get(authorId);
        CommentReactionsResponse reactionSummary =
                feedback.reactions().getOrDefault(id, CommentReactionsResponse.none(id));
        CommentVotesResponse voteSummary = feedback.votes().getOrDefault(id, CommentVotesResponse.none(id));
        boolean edited = comment.getUpdatedAt().isAfter(comment.getCreatedAt().plusSeconds(EDIT_TOLERANCE_SECONDS));

        return new ChapterCommentResponse(
                id,
                authorId,
                author == null ? null : author.pseudo(),
                author == null ? null : author.avatarUrl(),
                comment.getBody(),
                false,
                authorId.equals(feedback.readerId()),
                edited,
                comment.getCreatedAt(),
                comment.getUpdatedAt(),
                feedback.mentions().getOrDefault(id, List.of()),
                comment.getGifUrl(),
                comment.getGifPreviewUrl(),
                comment.getGifFavoriteKey(),
                comment.getGifWidth(),
                comment.getGifHeight(),
                reactionSummary.reactions(),
                reactionSummary.myReactions(),
                voteSummary.likes(),
                voteSummary.dislikes(),
                voteSummary.myVote(),
                replies,
                author == null || author.deleted());
    }

    private static ChapterCommentResponse tombstone(
            ChapterCommentEntity comment, List<ChapterCommentResponse> replies) {
        return new ChapterCommentResponse(
                comment.getId(), null, null, null, null, true, false, false,
                comment.getCreatedAt(), comment.getUpdatedAt(),
                List.of(), null, null, null, null, null, List.of(), List.of(), 0L, 0L, 0, replies, false);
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
