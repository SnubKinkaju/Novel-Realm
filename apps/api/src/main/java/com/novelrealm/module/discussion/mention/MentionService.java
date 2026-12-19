package com.novelrealm.module.discussion.mention;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.AccountDeletedEvent;
import com.novelrealm.module.account.directory.UserCardProjection;
import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.discussion.message.DiscussionErrorKind;
import com.novelrealm.module.discussion.message.MessagePostedEvent;
import com.novelrealm.module.discussion.message.SourceKind;
import com.novelrealm.platform.web.ApiException;

/** The {@code @pseudo} mentions of the discussion messages, resolved when a message is posted. */
@Service
public class MentionService {

    /** Each mention notifies someone: past this, a message is a mailing list rather than a conversation. */
    static final int MAX_MENTIONS = 5;

    private static final String MENTION_PREFIX = "@";

    private final CommentMentionRepository mentionRepository;
    private final UserDirectoryService userDirectory;

    MentionService(CommentMentionRepository mentionRepository, UserDirectoryService userDirectory) {
        this.mentionRepository = mentionRepository;
        this.userDirectory = userDirectory;
    }

    /**
     * Records the mentions of a message just posted, in its transaction, and returns those kept: the users that exist,
     * other than the author, whose {@code @pseudo} appears in the body. The client resolves the ids; the server checks
     * them, so that a modified client cannot notify someone with nothing visible in the message.
     *
     * @throws ApiException when the message mentions more people than allowed
     */
    @Transactional
    public List<MentionResponse> attach(MessagePostedEvent message, @Nullable List<Long> mentionedUserIds) {
        List<Long> candidates = candidatesOf(mentionedUserIds, message.authorId());

        if (candidates.isEmpty()) {
            return List.of();
        }

        Map<Long, UserCardProjection> cards = userDirectory.mentionCards(candidates, message.authorId(), true);
        List<UserCardProjection> written = candidates.stream()
                .map(cards::get)
                .filter(Objects::nonNull)
                .filter(card -> isWrittenIn(message.body(), card))
                .toList();

        mentionRepository.saveAll(written.stream()
                .map(card -> new CommentMentionEntity(message.kind(), message.messageId(), card.id(), card.pseudo()))
                .toList());
        return written.stream()
                .map(card -> new MentionResponse(card.id(), card.pseudo(), card.pseudo()))
                .toList();
    }

    /** The mentions of these messages, by message id: a message without mention has no entry. */
    @Transactional(readOnly = true)
    public Map<Long, List<MentionResponse>> mentionsOf(
            SourceKind kind, Collection<Long> messageIds, @Nullable Long viewer) {
        if (messageIds.isEmpty()) {
            return Map.of();
        }

        List<CommentMentionEntity> mentions = mentionRepository.findBySourceKindAndSourceIdIn(kind, messageIds);
        Set<Long> userIds = mentions.stream()
                .map(CommentMentionEntity::getMentionedUserId)
                .collect(Collectors.toSet());
        Map<Long, UserCardProjection> cards = userDirectory.mentionCards(userIds, viewer, false);

        return mentions.stream()
                .filter(mention -> cards.containsKey(mention.getMentionedUserId()))
                .collect(Collectors.groupingBy(
                        CommentMentionEntity::getSourceId,
                        Collectors.mapping(
                                mention -> new MentionResponse(
                                        mention.getMentionedUserId(),
                                        mention.getHandle(),
                                        Objects.requireNonNull(cards.get(mention.getMentionedUserId())).pseudo()),
                                Collectors.toList())));
    }

    @EventListener
    @Transactional
    void onAccountDeleted(AccountDeletedEvent event) {
        mentionRepository.deleteMentionsOf(event.userId());
    }

    /** Deletes the mentions of messages being deleted: no foreign key ties them to the message. */
    @Transactional
    public void deleteFor(SourceKind kind, Collection<Long> messageIds) {
        if (!messageIds.isEmpty()) {
            mentionRepository.deleteBySourceKindAndSourceIdIn(kind, messageIds);
        }
    }

    private static List<Long> candidatesOf(@Nullable List<Long> mentionedUserIds, Long authorId) {
        if (mentionedUserIds == null) {
            return List.of();
        }

        List<Long> candidates = mentionedUserIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .filter(userId -> !userId.equals(authorId))
                .toList();
        if (candidates.size() > MAX_MENTIONS) {
            throw new ApiException(DiscussionErrorKind.TOO_MANY_MENTIONS, Map.of("max", MAX_MENTIONS));
        }

        return candidates;
    }

    private static boolean isWrittenIn(String body, UserCardProjection card) {
        return body != null && body.contains(MENTION_PREFIX + card.pseudo());
    }
}
