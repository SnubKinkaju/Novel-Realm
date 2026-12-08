package com.novelrealm.module.discussion.reaction;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.discussion.message.EmojiValidator;
import com.novelrealm.module.discussion.reaction.CommentReactionRepository.ReactionUseProjection;

/**
 * Ranks the emoji a reader reacts with, on comments and on passages, by frecency: each reaction counts 1, halved every
 * two weeks, the half-life the app applies on the device. The reactions in direct messages carry no date and are left
 * out.
 */
@Service
class ReactionFrequencyService {

    /** The most recent reactions read: older ones weigh nearly nothing after a few half-lives. */
    static final int RECENT_USES = 2000;

    static final int MAX_LIMIT = 64;

    private static final double HALF_LIFE_SECONDS = Duration.ofDays(14).toSeconds();

    private final CommentReactionRepository reactionRepository;
    private final UserDirectoryService userDirectory;

    ReactionFrequencyService(CommentReactionRepository reactionRepository, UserDirectoryService userDirectory) {
        this.reactionRepository = reactionRepository;
        this.userDirectory = userDirectory;
    }

    /** The reader's emoji, most used first, at most {@code limit} of them (between 1 and 64). */
    @Transactional(readOnly = true)
    List<FrequentReactionResponse> frequent(String email, int limit) {
        return frequentOf(userDirectory.requireIdByEmail(email), limit, Instant.now());
    }

    List<FrequentReactionResponse> frequentOf(Long userId, int limit, Instant now) {
        int bounded = Math.clamp(limit, 1, MAX_LIMIT);

        return rank(reactionRepository.findRecentUses(userId, RECENT_USES), now, bounded);
    }

    // The emoji are qualified again, so that a heart stored without its selector by an older version counts with the
    // others; a value the validator refuses today is dropped.
    static List<FrequentReactionResponse> rank(List<ReactionUseProjection> uses, Instant now, int limit) {
        Map<String, Double> scores = new LinkedHashMap<>();

        for (ReactionUseProjection use : uses) {
            EmojiValidator.sanitize(use.getEmoji())
                    .ifPresent(emoji -> scores.merge(emoji, decayed(use.getCreatedAt(), now), Double::sum));
        }

        return scores.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .limit(limit)
                .map(entry -> new FrequentReactionResponse(entry.getKey(), entry.getValue()))
                .toList();
    }

    private static double decayed(Instant usedAt, Instant now) {
        double ageSeconds = Math.max(0, Duration.between(usedAt, now).toSeconds());

        return Math.pow(0.5, ageSeconds / HALF_LIFE_SECONDS);
    }
}
