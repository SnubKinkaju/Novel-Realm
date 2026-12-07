package com.novelrealm.module.discussion.reaction;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.HiddenMembersProjection;
import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.discussion.message.EmojiValidator;
import com.novelrealm.module.discussion.message.InvalidCommentException;
import com.novelrealm.module.discussion.message.SourceKind;

/**
 * The emoji reactions on the discussion messages. A reader may put several emoji on one message, each once. The module
 * that owns the message checks that it exists before calling.
 */
@Service
public class CommentReactionService {

    private final CommentReactionRepository reactionRepository;
    private final UserDirectoryService userDirectory;

    CommentReactionService(CommentReactionRepository reactionRepository, UserDirectoryService userDirectory) {
        this.reactionRepository = reactionRepository;
        this.userDirectory = userDirectory;
    }

    /**
     * Puts the emoji on the message, or removes it when the user had put it, and returns the reactions after it. The
     * toggles of one reader run one after the other: two taps at once would both find nothing to remove, and the
     * second insert would break the unique key.
     *
     * @throws InvalidCommentException when the string is not an emoji
     */
    @Transactional
    public CommentReactionsResponse toggle(SourceKind kind, Long messageId, Long userId, String rawEmoji) {
        String emoji = EmojiValidator.sanitize(rawEmoji)
                .orElseThrow(() -> new InvalidCommentException("Ce n'est pas un emoji valide"));

        userDirectory.lockWriter(userId);

        reactionRepository.findBySourceKindAndSourceIdAndUserIdAndEmoji(kind, messageId, userId, emoji)
                .ifPresentOrElse(
                        reactionRepository::delete,
                        () -> reactionRepository.save(new CommentReactionEntity(kind, messageId, userId, emoji)));
        reactionRepository.flush();

        return summarize(kind, List.of(messageId), userId, userDirectory.hiddenFrom(userId))
                .getOrDefault(messageId, CommentReactionsResponse.none(messageId));
    }

    /**
     * The reactions of these messages, by message id: a message without reaction has no entry.
     *
     * @param currentUserId the reader whose own reactions are marked, or null for an anonymous reader
     * @param hidden the members whose reactions the reader does not see, nor counts
     */
    @Transactional(readOnly = true)
    public Map<Long, CommentReactionsResponse> summarize(
            SourceKind kind, Collection<Long> messageIds, @Nullable Long currentUserId,
            HiddenMembersProjection hidden) {
        if (messageIds.isEmpty()) {
            return Map.of();
        }

        Map<Long, List<CommentReactionEntity>> reactionsByMessage =
                reactionRepository.findBySourceKindAndSourceIdIn(kind, messageIds).stream()
                        .filter(reaction -> !hidden.hides(reaction.getUserId()))
                        .collect(Collectors.groupingBy(
                                CommentReactionEntity::getSourceId, LinkedHashMap::new, Collectors.toList()));

        Map<Long, CommentReactionsResponse> summaries = new LinkedHashMap<>();
        reactionsByMessage.forEach((messageId, reactions) ->
                summaries.put(messageId, summaryOf(messageId, reactions, currentUserId)));
        return summaries;
    }

    /** Deletes the reactions of messages being deleted: no foreign key ties them to the message. */
    @Transactional
    public void deleteFor(SourceKind kind, Collection<Long> messageIds) {
        if (!messageIds.isEmpty()) {
            reactionRepository.deleteBySourceKindAndSourceIdIn(kind, messageIds);
        }
    }

    // The sort is stable: emoji used as often keep the order they first appeared in, the same from one call to the
    // next for the same rows.
    private static CommentReactionsResponse summaryOf(
            Long messageId, List<CommentReactionEntity> reactions, @Nullable Long currentUserId) {
        Map<String, Long> countsByEmoji = reactions.stream()
                .collect(Collectors.groupingBy(
                        CommentReactionEntity::getEmoji, LinkedHashMap::new, Collectors.counting()));
        List<EmojiTallyResponse> tallies = countsByEmoji.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .map(entry -> new EmojiTallyResponse(entry.getKey(), entry.getValue()))
                .toList();

        List<String> mine = reactions.stream()
                .filter(reaction -> reaction.getUserId().equals(currentUserId))
                .map(CommentReactionEntity::getEmoji)
                .toList();
        return new CommentReactionsResponse(messageId, tallies, mine);
    }
}
