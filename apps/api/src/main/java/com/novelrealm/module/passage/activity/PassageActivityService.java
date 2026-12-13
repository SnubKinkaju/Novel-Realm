package com.novelrealm.module.passage.activity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.discussion.message.DiscussionErrorKind;
import com.novelrealm.module.discussion.message.EmojiValidator;
import com.novelrealm.module.discussion.reaction.EmojiTallyResponse;
import com.novelrealm.module.passage.annotation.PassageAnchorService.ChapterAnchors;
import com.novelrealm.module.passage.annotation.PassageAnchorService;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity;
import com.novelrealm.module.passage.annotation.PassageAnnotationRepository.CommentTallyProjection;
import com.novelrealm.module.passage.annotation.PassageAnnotationRepository.ReactionTallyProjection;
import com.novelrealm.module.passage.annotation.PassageAnnotationRepository;
import com.novelrealm.platform.web.ApiException;

/**
 * The marks in the margin of the reader: the comments and reactions of every block of a chapter, counted in one call
 * when the chapter opens, and the reactions a reader toggles on a block. The anchors resolve on the current text, so
 * that a chapter ingested again shows its marks on the right paragraphs; an anchor whose block is gone points nowhere.
 * The comments and reactions of the members hidden from the reader are not counted.
 */
@Service
class PassageActivityService {

    /** The defaults of the quick reaction bar, for a reader who has not reacted yet; the full picker offers the rest. */
    static final List<String> QUICK_EMOJIS = List.of("❤️", "😂", "🤯", "😭", "🔥", "😱");

    private final PassageAnnotationRepository annotationRepository;
    private final PassageAnchorService anchorService;
    private final UserDirectoryService userDirectory;

    PassageActivityService(
            PassageAnnotationRepository annotationRepository,
            PassageAnchorService anchorService,
            UserDirectoryService userDirectory) {
        this.annotationRepository = annotationRepository;
        this.anchorService = anchorService;
        this.userDirectory = userDirectory;
    }

    @Transactional(readOnly = true)
    ChapterActivityResponse activity(String email, Long chapterId) {
        Long userId = userDirectory.requireIdByEmail(email);
        ChapterAnchors anchors = anchorService.anchorsOf(chapterId);
        Collection<Long> hidden = userDirectory.hiddenFrom(userId).asParameter();

        Map<Integer, BlockActivity> activityByBlock = new TreeMap<>();
        long orphanedComments =
                addComments(anchors, annotationRepository.tallyComments(chapterId, hidden), activityByBlock);
        addReactions(anchors, annotationRepository.tallyReactions(chapterId, userId, hidden), activityByBlock);

        return new ChapterActivityResponse(
                activityByBlock.entrySet().stream()
                        .map(block -> block.getValue().toResponse(block.getKey()))
                        .toList(),
                orphanedComments);
    }

    /**
     * Puts the emoji on the block, or removes it when the reader had put it; a reader may put several emojis on a
     * block. The toggles of one reader run one after the other: two taps at once would both find nothing to remove,
     * and both store the emoji.
     *
     * @throws ApiException when the block is not in the chapter or the string is not an emoji
     */
    @Transactional
    PassageReactionResponse react(String email, Long chapterId, ReactToPassageRequest request) {
        Long userId = userDirectory.requireIdByEmail(email);
        ChapterAnchors anchors = anchorService.anchorsOf(chapterId);
        Anchor anchor = anchors.requireAnchor(request.blockIndex());
        String emoji = EmojiValidator.sanitize(request.emoji())
                .orElseThrow(() -> new ApiException(DiscussionErrorKind.INVALID_EMOJI));

        userDirectory.lockWriter(userId);

        List<PassageAnnotationEntity> onThisBlock = annotationRepository.findReactions(anchor, userId).stream()
                .filter(reaction -> emoji.equals(qualified(reaction.getEmoji())))
                .filter(reaction -> anchors.resolvesTo(
                        reaction.getBlockIndex(), reaction.getTextHash(), anchor.blockIndex()))
                .toList();

        if (onThisBlock.isEmpty()) {
            annotationRepository.save(PassageAnnotationEntity.reaction(userId, anchor, emoji));
        } else {
            annotationRepository.deleteAll(onThisBlock);
        }

        // Counted again from the database, or the chip would jump back under the finger.
        annotationRepository.flush();

        return reactionsOf(anchors, anchor, userId);
    }

    /**
     * The emoji of a stored reaction as the validator qualifies it today. Rows stored before may hold {@code ❤} for
     * {@code ❤️}: they count as the same reaction, and the reader's toggle removes them. A stored string the validator
     * no longer accepts stays as it is.
     */
    private static @Nullable String qualified(@Nullable String stored) {
        return stored == null ? null : EmojiValidator.sanitize(stored).orElse(stored);
    }

    /** Adds the comments on live passages, and returns how many hang on passages gone from the chapter. */
    private static long addComments(
            ChapterAnchors anchors,
            List<CommentTallyProjection> tallies,
            Map<Integer, BlockActivity> activityByBlock) {
        long orphanedComments = 0;

        for (CommentTallyProjection tally : tallies) {
            int blockIndex = anchors.resolve(tally.getBlockIndex(), tally.getTextHash());

            if (blockIndex == ChapterAnchors.DEAD) {
                orphanedComments += tally.getTotal();
            } else {
                activityByBlock.computeIfAbsent(blockIndex, index -> new BlockActivity()).addComments(tally.getTotal());
            }
        }

        return orphanedComments;
    }

    /** Adds the reactions on live passages; those on a passage gone are dropped, having nothing left to read. */
    private static void addReactions(
            ChapterAnchors anchors,
            List<ReactionTallyProjection> tallies,
            Map<Integer, BlockActivity> activityByBlock) {
        for (ReactionTallyProjection tally : tallies) {
            int blockIndex = anchors.resolve(tally.getBlockIndex(), tally.getTextHash());

            if (blockIndex != ChapterAnchors.DEAD) {
                activityByBlock.computeIfAbsent(blockIndex, index -> new BlockActivity())
                        .addReaction(tally.getEmoji(), tally.getTotal(), tally.getMine() > 0);
            }
        }
    }

    private PassageReactionResponse reactionsOf(ChapterAnchors anchors, Anchor anchor, Long userId) {
        BlockActivity activity = new BlockActivity();
        Collection<Long> hidden = userDirectory.hiddenFrom(userId).asParameter();

        annotationRepository.tallyReactions(anchor.chapterId(), userId, hidden).stream()
                .filter(tally -> anchor.textHash().equals(tally.getTextHash()))
                .filter(tally -> anchors.resolvesTo(tally.getBlockIndex(), tally.getTextHash(), anchor.blockIndex()))
                .forEach(tally -> activity.addReaction(tally.getEmoji(), tally.getTotal(), tally.getMine() > 0));
        return activity.toReactionResponse(anchor.blockIndex());
    }

    /**
     * The activity of one block while the rows of a chapter add up. Emojis come from the full keyboard, so they sort
     * by count, most first, then by the emoji itself: the order stays the same from one call to the next.
     */
    private static final class BlockActivity {

        private static final Comparator<Map.Entry<String, Long>> MOST_USED_FIRST =
                Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey());

        private long comments;
        private final Map<String, Long> countsByEmoji = new LinkedHashMap<>();
        private final List<String> myReactions = new ArrayList<>();

        void addComments(long count) {
            comments += count;
        }

        void addReaction(String storedEmoji, long count, boolean mine) {
            String emoji = qualified(storedEmoji);

            if (emoji == null) {
                return;
            }

            countsByEmoji.merge(emoji, count, Long::sum);

            // Two rows of the reader may land here: two anchors resolving to this block after the chapter was ingested
            // again, or two forms of one emoji stored before the emojis were qualified.
            if (mine && !myReactions.contains(emoji)) {
                myReactions.add(emoji);
            }
        }

        BlockActivityResponse toResponse(int blockIndex) {
            return new BlockActivityResponse(blockIndex, comments, tallies(), List.copyOf(myReactions));
        }

        PassageReactionResponse toReactionResponse(int blockIndex) {
            return new PassageReactionResponse(blockIndex, List.copyOf(myReactions), tallies());
        }

        private List<EmojiTallyResponse> tallies() {
            return countsByEmoji.entrySet().stream()
                    .sorted(MOST_USED_FIRST)
                    .map(entry -> new EmojiTallyResponse(entry.getKey(), entry.getValue()))
                    .toList();
        }
    }
}
