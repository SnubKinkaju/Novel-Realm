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
 * The same counts also go out unresolved, one per anchor, for an app that resolves them on its own blocks. The
 * comments and reactions of the members hidden from the reader are not counted.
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

        List<CommentTallyProjection> comments = annotationRepository.tallyComments(chapterId, hidden);
        List<ReactionTallyProjection> reactions = annotationRepository.tallyReactions(chapterId, userId, hidden);

        Map<Integer, BlockActivity> activityByBlock = new TreeMap<>();
        long orphanedComments = addComments(anchors, comments, activityByBlock);
        addReactions(anchors, reactions, activityByBlock);

        return new ChapterActivityResponse(
                activityByBlock.entrySet().stream()
                        .map(block -> block.getValue().toResponse(block.getKey()))
                        .toList(),
                orphanedComments,
                activityByPassage(comments, reactions));
    }

    /**
     * Puts the emoji on the block, or removes it when the reader had put it; a reader may put several emojis on a
     * block. The app removes a reaction by the anchor it was stored with, which may name a former text of the block.
     * The toggles of one reader run one after the other: two taps at once would both find nothing to remove, and both
     * store the emoji. Only the anchor of a new reaction is compared with the server's text.
     *
     * @throws ApiException when the app names by its index only a block the server's text does not hold, or the string
     *         is not an emoji
     */
    @Transactional
    PassageReactionResponse react(String email, Long chapterId, ReactToPassageRequest request) {
        Long userId = userDirectory.requireIdByEmail(email);
        ChapterAnchors anchors = anchorService.anchorsOf(chapterId);
        Anchor anchor = anchors.anchorFor(request.anchor());
        String emoji = EmojiValidator.sanitize(request.emoji())
                .orElseThrow(() -> new ApiException(DiscussionErrorKind.INVALID_EMOJI));

        userDirectory.lockWriter(userId);

        List<PassageAnnotationEntity> onThisBlock = annotationRepository.findReactions(anchor, userId).stream()
                .filter(reaction -> emoji.equals(qualified(reaction.getEmoji())))
                .filter(reaction -> anchors.standsOn(reaction.anchor(), anchor))
                .toList();

        if (onThisBlock.isEmpty()) {
            anchors.compareWithText(anchor);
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

    /** The counts of each anchor as written, in the order of the blocks, for the app to place. */
    private static List<PassageActivityResponse> activityByPassage(
            List<CommentTallyProjection> comments, List<ReactionTallyProjection> reactions) {
        Map<StoredPassage, BlockActivity> activityByPassage = new TreeMap<>(StoredPassage.IN_READING_ORDER);

        comments.forEach(tally -> activityByPassage.computeIfAbsent(StoredPassage.of(tally), key -> new BlockActivity())
                .addComments(tally.getTotal()));
        reactions.forEach(tally -> activityByPassage.computeIfAbsent(StoredPassage.of(tally), key -> new BlockActivity())
                .addReaction(tally.getEmoji(), tally.getTotal(), tally.getMine() > 0));

        return activityByPassage.entrySet().stream()
                .map(passage -> passage.getValue().toPassageResponse(passage.getKey()))
                .toList();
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
                .filter(tally -> anchors.standsOn(new Anchor(anchor.chapterId(), tally.getBlockIndex(),
                        tally.getTextHash(), tally.getPrevHash(), tally.getNextHash()), anchor))
                .forEach(tally -> activity.addReaction(tally.getEmoji(), tally.getTotal(), tally.getMine() > 0));
        return activity.toReactionResponse(anchor);
    }

    /** An anchor as stored: the block index when written, the hash of the block and those of its neighbours. */
    private record StoredPassage(int blockIndex, String textHash, @Nullable String prevHash, @Nullable String nextHash) {

        static final Comparator<StoredPassage> IN_READING_ORDER = Comparator.comparingInt(StoredPassage::blockIndex)
                .thenComparing(StoredPassage::textHash)
                .thenComparing(StoredPassage::prevHash, Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(StoredPassage::nextHash, Comparator.nullsFirst(Comparator.naturalOrder()));

        static StoredPassage of(CommentTallyProjection tally) {
            return new StoredPassage(tally.getBlockIndex(), tally.getTextHash(), tally.getPrevHash(), tally.getNextHash());
        }

        static StoredPassage of(ReactionTallyProjection tally) {
            return new StoredPassage(tally.getBlockIndex(), tally.getTextHash(), tally.getPrevHash(), tally.getNextHash());
        }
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

        PassageReactionResponse toReactionResponse(Anchor anchor) {
            return new PassageReactionResponse(anchor.blockIndex(), List.copyOf(myReactions), tallies(),
                    anchor.textHash(), anchor.prevHash(), anchor.nextHash());
        }

        PassageActivityResponse toPassageResponse(StoredPassage passage) {
            return new PassageActivityResponse(passage.blockIndex(), passage.textHash(), passage.prevHash(),
                    passage.nextHash(), comments, tallies(), List.copyOf(myReactions));
        }

        private List<EmojiTallyResponse> tallies() {
            return countsByEmoji.entrySet().stream()
                    .sorted(MOST_USED_FIRST)
                    .map(entry -> new EmojiTallyResponse(entry.getKey(), entry.getValue()))
                    .toList();
        }
    }
}
