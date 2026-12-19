package com.novelrealm.module.discussion.reaction;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.HiddenMembersProjection;
import com.novelrealm.module.account.directory.UserCardProjection;
import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.discussion.message.SourceKind;

/**
 * Who put which emoji on a message, fetched when the reader opens the list rather than carried in every thread. The
 * module that owns the message checks that it exists before calling.
 */
@Service
public class CommentReactorService {

    private final CommentReactionRepository reactionRepository;
    private final UserDirectoryService userDirectory;

    CommentReactorService(CommentReactionRepository reactionRepository, UserDirectoryService userDirectory) {
        this.reactionRepository = reactionRepository;
        this.userDirectory = userDirectory;
    }

    /**
     * The reactions of the message, newest first; a reaction whose author no longer exists, or is hidden from the reader,
     * is left out.
     */
    @Transactional(readOnly = true)
    public List<ReactorResponse> reactors(SourceKind kind, Long messageId, Long currentUserId) {
        HiddenMembersProjection hidden = userDirectory.hiddenFrom(currentUserId);
        List<CommentReactionEntity> reactions =
                reactionRepository.findBySourceKindAndSourceIdOrderByCreatedAtDescIdDesc(kind, messageId).stream()
                        .filter(reaction -> !hidden.hides(reaction.getUserId()))
                        .toList();
        Map<Long, UserCardProjection> cards = userDirectory.cardsByIds(
                reactions.stream().map(CommentReactionEntity::getUserId).distinct().toList());

        return reactions.stream()
                .filter(reaction -> cards.containsKey(reaction.getUserId()))
                .map(reaction -> toReactor(
                        reaction, Objects.requireNonNull(cards.get(reaction.getUserId())), currentUserId))
                .toList();
    }

    private static ReactorResponse toReactor(
            CommentReactionEntity reaction, UserCardProjection card, Long currentUserId) {
        return new ReactorResponse(
                reaction.getEmoji(), card.id(), card.pseudo(), card.avatarUrl(), card.id().equals(currentUserId),
                card.deleted());
    }
}
